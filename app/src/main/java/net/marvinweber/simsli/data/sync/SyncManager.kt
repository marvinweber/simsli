package net.marvinweber.simsli.data.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.marvinweber.simsli.data.local.SimsliDatabase
import net.marvinweber.simsli.data.local.dao.CategoryDao
import net.marvinweber.simsli.data.local.dao.HouseholdDao
import net.marvinweber.simsli.data.local.dao.ItemDao
import net.marvinweber.simsli.data.local.dao.ItemStoreDao
import net.marvinweber.simsli.data.local.dao.ItemStoreGroupDao
import net.marvinweber.simsli.data.local.dao.ListEntryDao
import net.marvinweber.simsli.data.local.dao.OutboxDao
import net.marvinweber.simsli.data.local.dao.StoreCategoryDao
import net.marvinweber.simsli.data.local.dao.StoreDao
import net.marvinweber.simsli.data.local.dao.StoreGroupDao
import net.marvinweber.simsli.data.local.dao.SyncStateDao
import net.marvinweber.simsli.data.local.entity.DbHousehold
import net.marvinweber.simsli.data.local.entity.DbOutboxEntry
import net.marvinweber.simsli.data.local.entity.DbSyncState
import net.marvinweber.simsli.data.remote.SimsliRemoteDataSource
import net.marvinweber.simsli.data.remote.dto.CategoryDto
import net.marvinweber.simsli.data.remote.dto.FlushRequestDto
import net.marvinweber.simsli.data.remote.dto.HouseholdDto
import net.marvinweber.simsli.data.remote.dto.ItemDto
import net.marvinweber.simsli.data.remote.dto.ItemStoreDto
import net.marvinweber.simsli.data.remote.dto.ItemStoreGroupDto
import net.marvinweber.simsli.data.remote.dto.ListEntryDto
import net.marvinweber.simsli.data.remote.dto.StoreCategoryDto
import net.marvinweber.simsli.data.remote.dto.StoreDto
import net.marvinweber.simsli.data.remote.dto.StoreGroupDto
import net.marvinweber.simsli.data.remote.mapper.toDb
import net.marvinweber.simsli.data.remote.mapper.toDto
import net.marvinweber.simsli.BuildConfig
import net.marvinweber.simsli.data.repository.AuthRepository
import net.marvinweber.simsli.data.sync.pipeline.DeltaPuller
import net.marvinweber.simsli.data.sync.pipeline.EntryGarbageCollector
import net.marvinweber.simsli.data.sync.pipeline.OutboxPusher
import net.marvinweber.simsli.data.repository.AuthState
import net.marvinweber.simsli.di.ApplicationScope
import net.marvinweber.simsli.di.IoDispatcher
import net.marvinweber.simsli.domain.AppVersionCheck
import net.marvinweber.simsli.domain.model.ItemType
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.math.abs
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Two-way delta sync between Room and the Simsli Go backend:
 *
 *  1. resolveHousehold — ensures the signed-in user belongs to a household on the server
 *  2. flushOutbox — pushes pending local writes in an atomic flush request
 *  3. pullDeltas — pulls server rows with updated_at newer than the local watermark
 *  4. gcExpiredEntries — removes checked-off entries past the "Recently checked" TTL
 *
 * Runs are serialized; a failed run leaves its state consistent for a retry.
 */

/** Raised when the server reports a `min_app_version` newer than the installed app. */
data class AppUpdateNotice(
    val minAppVersion: String,
    val appVersion: String
)

@Singleton
class SyncManager @Inject constructor(
    private val authRepository: AuthRepository,
    private val remoteDataSource: SimsliRemoteDataSource,
    private val db: SimsliDatabase,
    private val householdDao: HouseholdDao,
    private val storeDao: StoreDao,
    private val itemDao: ItemDao,
    private val itemStoreDao: ItemStoreDao,
    private val storeGroupDao: StoreGroupDao,
    private val itemStoreGroupDao: ItemStoreGroupDao,
    private val listEntryDao: ListEntryDao,
    private val categoryDao: CategoryDao,
    private val storeCategoryDao: StoreCategoryDao,
    private val syncStateDao: SyncStateDao,
    private val outboxDao: OutboxDao,
    private val syncScheduler: SyncScheduler,
    private val connectivityObserver: ConnectivityObserver,
    private val diag: SyncDiagnostics,
    @ApplicationScope private val externalScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val outboxPusher: OutboxPusher = OutboxPusher(
        householdDao, storeDao, itemDao, itemStoreDao, storeGroupDao,
        itemStoreGroupDao, listEntryDao, categoryDao, storeCategoryDao,
        syncStateDao, outboxDao, remoteDataSource, diag
    ),
    private val deltaPuller: DeltaPuller = DeltaPuller(
        householdDao, storeDao, itemDao, itemStoreDao, storeGroupDao,
        itemStoreGroupDao, listEntryDao, categoryDao, storeCategoryDao,
        syncStateDao, remoteDataSource, diag
    ),
    private val entryGarbageCollector: EntryGarbageCollector = EntryGarbageCollector(
        db, listEntryDao, itemDao, outboxDao, diag
    )
) {
    private val mutex = Mutex()

    /** Number of sync runs currently executing or waiting on the mutex. */
    private val pendingSyncs = MutableStateFlow(0)

    /** True while a sync is running (or queued behind one) — drives the UI progress indicator. */
    val isSyncing: StateFlow<Boolean> = pendingSyncs
        .map { it > 0 }
        .stateIn(externalScope, SharingStarted.Eagerly, false)

    /** True when the last signed-in sync run failed (network or server error). Resets per process. */
    private val _lastSyncFailed = MutableStateFlow(false)

    /**
     * True while a signed-in user's data cannot reach the server: either the device
     * has no usable network, or the most recent sync attempt failed. Drives the
     * top-bar warning icon. Not persisted — a fresh process starts optimistic and
     * the sign-in sync run corrects it within seconds if the server is still down.
     */
    val isOffline: StateFlow<Boolean> = combine(
        connectivityObserver.isOnline,
        _lastSyncFailed,
        authRepository.authState
    ) { online, lastFailed, authState ->
        authState is AuthState.SignedIn && (!online || lastFailed)
    }.stateIn(externalScope, SharingStarted.Eagerly, false)

    /**
     * True while a signed-in user has local writes queued in the outbox that have
     * not reached the server yet (SYNC-5). Signed-in gated like [isOffline] —
     * signed-out devices enqueue to the outbox too, but have no sync path.
     */
    val hasPendingWrites: StateFlow<Boolean> = combine(
        outboxDao.countFlow(),
        authRepository.authState
    ) { pendingCount, authState ->
        authState is AuthState.SignedIn && pendingCount > 0
    }.stateIn(externalScope, SharingStarted.Eagerly, false)

    /** Update notice state, set once per process when a min-app-version mismatch is detected. */
    private val _appUpdateNotice = MutableStateFlow<AppUpdateNotice?>(null)

    /** Non-null while the "please update" notice should be visible. */
    val appUpdateNotice: StateFlow<AppUpdateNotice?> = _appUpdateNotice.asStateFlow()

    private var minVersionChecked = false

    @Volatile
    private var updateNoticeDismissed = false

    /** Dismisses the update notice for the rest of the process lifetime. */
    fun dismissAppUpdateNotice() {
        updateNoticeDismissed = true
        _appUpdateNotice.value = null
    }

    /**
     * Once per process, after the first successful server contact: compares the
     * server-advertised `min_app_version` against the installed version and raises
     * the update notice when the app is behind. Never fails the surrounding sync.
     */
    private suspend fun checkMinAppVersion() {
        if (minVersionChecked || updateNoticeDismissed) return
        minVersionChecked = true
        try {
            val info = remoteDataSource.getServerInfo()
            if (AppVersionCheck.isOutdated(info.minAppVersion, BuildConfig.VERSION_NAME)) {
                diag.w(TAG, "Server requires min app version ${info.minAppVersion}, running ${BuildConfig.VERSION_NAME}")
                _appUpdateNotice.value = AppUpdateNotice(info.minAppVersion, BuildConfig.VERSION_NAME)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diag.d(TAG, "Min-version check skipped: server info unavailable (${e.message})")
        }
    }

    /** Watches auth state and syncs after every sign-in (including session restore at app start). */
    fun start() {
        externalScope.launch {
            authRepository.authState.collect { state ->
                diag.d(TAG, "Auth state: $state")
                if (state is AuthState.SignedIn) {
                    syncNow("auth")
                }
            }
        }
        externalScope.launch {
            // Retry as soon as the network comes back — otherwise the next sync
            // would wait for a write or realtime event that may never arrive.
            var wasOnline = connectivityObserver.isOnline.value
            connectivityObserver.isOnline.collect { online ->
                if (online && !wasOnline && authRepository.currentUserId() != null) {
                    diag.d(TAG, "Network restored — requesting sync")
                    syncScheduler.requestSync("connectivity-restored")
                }
                wasOnline = online
            }
        }
        externalScope.launch {
            // Debounced: a burst of writes / realtime events collapses into one sync.
            // The run itself must NOT be cancellable (collectLatest would kill it when
            // the next poke arrives — e.g. the realtime echo of its own flush): a run
            // cancelled between the server flush and the outbox delete re-pushes the
            // same rows forever, and one cancelled mid-apply never advances the
            // watermark, so every pull returns the same deltas — a self-sustaining
            // refresh loop with two devices online. NonCancellable defers the
            // cancellation until the run has finished.
            syncScheduler.requests.collectLatest {
                delay(SyncScheduler.DEBOUNCE_MS)
                withContext(NonCancellable) {
                    syncNow("debounced")
                }
            }
        }
    }

    suspend fun syncNow(trigger: String = "manual"): Result<Unit> {
        pendingSyncs.update { it + 1 }
        val startedAt = System.currentTimeMillis()
        try {
            return mutex.withLock {
                withContext(ioDispatcher) {
                    try {
                        val userId = authRepository.currentUserId()
                            ?: return@withContext Result.success(Unit) // signed out — flag untouched, nothing to sync

                        diag.d(TAG, "Sync ($trigger) started")
                        resolveHousehold(userId)
                        outboxPusher.enqueueInitialUploadIfNeeded()
                        outboxPusher.flushOutbox(userId)
                        deltaPuller.pullDeltas()
                        entryGarbageCollector.gcExpiredEntries()
                        checkMinAppVersion()
                        _lastSyncFailed.value = false
                        Result.success(Unit).also {
                            // Outbox size after the run: in a refill loop this never reaches 0.
                            diag.d(
                                TAG,
                                "Sync ($trigger) finished in ${System.currentTimeMillis() - startedAt}ms, " +
                                    "outbox now ${outboxDao.getAll().size}"
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _lastSyncFailed.value = true
                        diag.w(
                            TAG,
                            "Sync ($trigger) failed after ${System.currentTimeMillis() - startedAt}ms: " +
                                "${e.javaClass.simpleName}: ${e.message}"
                        )
                        Result.failure(e)
                    }
                }
            }
        } finally {
            pendingSyncs.update { (it - 1).coerceAtLeast(0) }
        }
    }

    /**
     * Full resync: pushes pending local writes, then wipes local data and
     * re-downloads everything from the server. The watermarks go down with the
     * wipe, so the next pull starts from EPOCH — the server state becomes the
     * local state, recovering from any delta-sync drift.
     *
     * The flush runs first and its failure aborts the resync before the wipe —
     * a failed flush must not destroy unsynced writes.
     */
    suspend fun fullResync(trigger: String = "manual"): Result<Unit> {
        pendingSyncs.update { it + 1 }
        val startedAt = System.currentTimeMillis()
        try {
            return mutex.withLock {
                withContext(ioDispatcher) {
                    try {
                        val userId = authRepository.currentUserId()
                            ?: return@withContext Result.success(Unit) // signed out — flag untouched, nothing to resync

                        diag.d(TAG, "Full resync ($trigger) started")
                        resolveHousehold(userId)
                        outboxPusher.enqueueInitialUploadIfNeeded()
                        outboxPusher.flushOutbox(userId)
                        diag.d(TAG, "Full resync: wiping local data, re-pulling from server")
                        db.clearAllTables()
                        // resolveHousehold re-pulls the remote household record (the wipe
                        // removed the local one); pullDeltas sees no watermarks and pulls
                        // everything since EPOCH.
                        resolveHousehold(userId)
                        deltaPuller.pullDeltas()
                        entryGarbageCollector.gcExpiredEntries()
                        checkMinAppVersion()
                        _lastSyncFailed.value = false
                        Result.success(Unit).also {
                            diag.d(TAG, "Full resync ($trigger) finished in ${System.currentTimeMillis() - startedAt}ms")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _lastSyncFailed.value = true
                        diag.w(
                            TAG,
                            "Full resync ($trigger) failed after ${System.currentTimeMillis() - startedAt}ms: " +
                                "${e.javaClass.simpleName}: ${e.message}"
                        )
                        Result.failure(e)
                    }
                }
            }
        } finally {
            pendingSyncs.update { (it - 1).coerceAtLeast(0) }
        }
    }

    /**
     * Wipes all local app data — every Room table, including outbox and watermarks.
     */
    suspend fun wipeLocalData() {
        mutex.withLock {
            withContext(ioDispatcher) {
                diag.d(TAG, "Wiping all local data")
                db.clearAllTables()
            }
        }
    }

    private companion object {
        const val TAG = "SimsliSync"

        /** Device-vs-server clock differences above this are logged as warnings. */
        const val SKEW_LOG_THRESHOLD_MS = 2_000L

        /** Max rows itemized with id/updated_at in a single pull/flush log line. */
        const val MAX_LOGGED_IDS = 8
    }

    // --- 1. Household resolution ------------------------------------------------

    private suspend fun resolveHousehold(userId: String) {
        val localHousehold = householdDao.getHouseholdOnce()
        val memberships = remoteDataSource.getMyMemberships(userId)

        when {
            // First sync of an offline household: the server adopts the local household
            // id, keeping every local UUID reference valid.
            memberships.isEmpty() && localHousehold != null -> {
                val wasSynced = syncStateDao.get(SyncContract.KEY_INITIAL_UPLOAD_DONE) != null
                if (wasSynced) {
                    diag.d(TAG, "Household: user was removed from household, wiping local data")
                    db.clearAllTables()
                    val now = Instant.now()
                    val newHh = DbHousehold(
                        id = UUID.randomUUID().toString(),
                        name = "My household",
                        createdAt = now,
                        updatedAt = now
                    )
                    householdDao.insert(newHh)
                } else {
                    diag.d(TAG, "Household: adopting offline household ${localHousehold.id} server-side")
                    remoteDataSource.createHouseholdWithOwner(localHousehold.id, localHousehold.name)
                }
            }

            // Fresh account on a fresh device
            memberships.isEmpty() && localHousehold == null -> {
                diag.d(TAG, "Household: fresh account + fresh device, creating household")
                val now = Instant.now()
                val household = DbHousehold(
                    id = UUID.randomUUID().toString(),
                    name = "My household",
                    createdAt = now,
                    updatedAt = now
                )
                householdDao.insert(household)
                remoteDataSource.createHouseholdWithOwner(household.id, household.name)
            }

            // Account already belongs to a household
            else -> {
                val remoteHouseholdId = memberships.first().householdId
                if (localHousehold == null) {
                    diag.d(TAG, "Household: pulling remote household $remoteHouseholdId (no local one)")
                    householdDao.insert(remoteDataSource.getHousehold(remoteHouseholdId).toDb())
                } else if (localHousehold.id != remoteHouseholdId) {
                    diag.d(TAG, "Household: id mismatch, switching to remote household $remoteHouseholdId")
                    db.clearAllTables()
                    householdDao.insert(remoteDataSource.getHousehold(remoteHouseholdId).toDb())
                }
            }
        }
    }
}
