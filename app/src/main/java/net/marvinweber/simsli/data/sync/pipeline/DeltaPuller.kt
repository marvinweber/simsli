package net.marvinweber.simsli.data.sync.pipeline

import net.marvinweber.simsli.data.local.dao.CategoryDao
import net.marvinweber.simsli.data.local.dao.HouseholdDao
import net.marvinweber.simsli.data.local.dao.ItemDao
import net.marvinweber.simsli.data.local.dao.ItemStoreDao
import net.marvinweber.simsli.data.local.dao.ItemStoreGroupDao
import net.marvinweber.simsli.data.local.dao.ListEntryDao
import net.marvinweber.simsli.data.local.dao.StoreCategoryDao
import net.marvinweber.simsli.data.local.dao.StoreDao
import net.marvinweber.simsli.data.local.dao.StoreGroupDao
import net.marvinweber.simsli.data.local.dao.SyncStateDao
import net.marvinweber.simsli.data.local.entity.DbSyncState
import net.marvinweber.simsli.data.remote.mapper.toDb
import net.marvinweber.simsli.data.remote.SimsliRemoteDataSource
import net.marvinweber.simsli.data.sync.SyncContract
import net.marvinweber.simsli.data.sync.SyncDiagnostics
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class DeltaPuller @Inject constructor(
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
    private val remoteDataSource: SimsliRemoteDataSource,
    private val diag: SyncDiagnostics
) {
    suspend fun pullDeltas() {
        val household = householdDao.getHouseholdOnce() ?: return

        val watermarkKeys = listOf(
            SyncContract.TABLE_HOUSEHOLDS,
            SyncContract.TABLE_STORES,
            SyncContract.TABLE_CATEGORIES,
            SyncContract.TABLE_ITEMS,
            SyncContract.TABLE_LIST_ENTRIES,
            SyncContract.TABLE_STORE_GROUPS
        )
        val since = watermarkKeys.mapNotNull { syncStateDao.get(it)?.lastSyncedAt }.minOrNull() ?: Instant.EPOCH
        // Overlap the watermark slightly so concurrent server writes or microsecond
        // truncation at the boundary can never fall behind lastSyncedAt. Pulls are idempotent.
        val querySince = if (since > Instant.EPOCH) {
            since.minusMillis(WATERMARK_OVERLAP_MS).coerceAtLeast(Instant.EPOCH)
        } else {
            Instant.EPOCH
        }

        diag.d(TAG, "Pulling deltas since $querySince (watermark=$since)")
        val deltas = remoteDataSource.getDeltas(household.id, querySince)

        // 1. Household
        deltas.household?.let {
            diag.d(TAG, "Pull: household ua=${it.updatedAt}")
            householdDao.insert(it.toDb())
        }

        // 2. Store groups (before stores, which carry groupId)
        deltas.storeGroups?.map { it.toDb() }?.let { rows ->
            if (rows.isNotEmpty()) diag.d(TAG, "Pull: ${rows.size} store_groups ${describe(rows, { it.id }, { it.updatedAt })}")
            storeGroupDao.insertAll(rows)
        }

        // 3. Stores
        deltas.stores?.map { it.toDb() }?.let { rows ->
            if (rows.isNotEmpty()) diag.d(TAG, "Pull: ${rows.size} stores ${describe(rows, { it.id }, { it.updatedAt })}")
            storeDao.insertAll(rows)
        }

        // 3. Categories
        deltas.categories?.map { it.toDb() }?.let { rows ->
            if (rows.isNotEmpty()) diag.d(TAG, "Pull: ${rows.size} categories ${describe(rows, { it.id }, { it.updatedAt })}")
            categoryDao.insertAll(rows)
        }

        // 4. Items
        deltas.items?.map { it.toDb() }?.let { rows ->
            if (rows.isNotEmpty()) diag.d(TAG, "Pull: ${rows.size} items ${describe(rows, { it.id }, { it.updatedAt })}")
            itemDao.insertAll(rows)
        }

        // 5. List entries
        deltas.listEntries?.map { it.toDb() }?.let { rows ->
            if (rows.isNotEmpty()) diag.d(TAG, "Pull: ${rows.size} list_entries ${describe(rows, { it.id }, { it.updatedAt })}")
            listEntryDao.insertAll(rows)
        }

        // 5b. Reconcile deleted list entries: hard-deleted entries on the server
        // leave no tombstone, so prune any local entry whose id is no longer active.
        // Guarded by null check for compatibility with older servers.
        deltas.activeEntryIds?.let { activeIds ->
            val remoteIds = activeIds.toSet()
            val removed = listEntryDao.getAllByHousehold(household.id)
                .map { it.id }
                .filter { it !in remoteIds }
            if (removed.isNotEmpty()) {
                diag.d(TAG, "Reconcile list_entries: ${removed.size} deleted remotely")
                removed.forEach { id -> listEntryDao.delete(id) }
            }
        }

        // 6. Full reconcile item_stores
        deltas.itemStores?.let { remoteRows ->
            val localKeys = itemStoreDao.getAllForHousehold(household.id)
                .map { it.itemId to it.storeId }
                .toSet()
            itemStoreDao.insertAll(remoteRows.map { it.toDb() })
            val remoteKeys = remoteRows.map { it.itemId to it.storeId }.toSet()
            val removed = localKeys - remoteKeys
            if (remoteRows.isNotEmpty() || removed.isNotEmpty()) {
                diag.d(TAG, "Reconcile item_stores: ${remoteRows.size} remote, $removed removed locally")
            }
            removed.forEach { (itemId, storeId) ->
                itemStoreDao.delete(itemId, storeId)
            }
        }

        // 7. Full reconcile store_categories
        deltas.storeCategories?.let { remoteRows ->
            val localKeys = storeCategoryDao.getAllForHousehold(household.id)
                .map { it.storeId to it.categoryId }
                .toSet()
            storeCategoryDao.insertAll(remoteRows.map { it.toDb() })
            val remoteKeys = remoteRows.map { it.storeId to it.categoryId }.toSet()
            val removed = localKeys - remoteKeys
            if (remoteRows.isNotEmpty() || removed.isNotEmpty()) {
                diag.d(TAG, "Reconcile store_categories: ${remoteRows.size} remote, $removed removed locally")
            }
            removed.forEach { (storeId, categoryId) ->
                storeCategoryDao.delete(storeId, categoryId)
            }
        }

        // 8. Full reconcile item_store_groups
        deltas.itemStoreGroups?.let { remoteRows ->
            val localKeys = itemStoreGroupDao.getAllForHousehold(household.id)
                .map { it.itemId to it.groupId }
                .toSet()
            itemStoreGroupDao.insertAll(remoteRows.map { it.toDb() })
            val remoteKeys = remoteRows.map { it.itemId to it.groupId }.toSet()
            val removed = localKeys - remoteKeys
            if (remoteRows.isNotEmpty() || removed.isNotEmpty()) {
                diag.d(TAG, "Reconcile item_store_groups: ${remoteRows.size} remote, $removed removed locally")
            }
            removed.forEach { (itemId, groupId) ->
                itemStoreGroupDao.delete(itemId, groupId)
            }
        }

        val serverTime = try {
            Instant.parse(deltas.serverTime)
        } catch (e: Exception) {
            diag.w(TAG, "Pull: unparseable server_time '${deltas.serverTime}', using device clock")
            Instant.now()
        }
        watermarkKeys.forEach { key ->
            syncStateDao.upsert(DbSyncState(key, serverTime))
        }

        val skewMs = Duration.between(serverTime, Instant.now()).toMillis()
        if (abs(skewMs) > SKEW_LOG_THRESHOLD_MS) {
            diag.w(TAG, "Clock skew: device is ${skewMs}ms ${if (skewMs > 0) "ahead of" else "behind"} server_time")
        }
        diag.d(TAG, "Pull done: watermarks set to $serverTime (skew ${skewMs}ms)")
    }

    private fun <T> describe(rows: List<T>, id: (T) -> String, updatedAt: (T) -> Instant): String =
        formatEntries(rows.map { id(it) to updatedAt(it) })

    private fun formatEntries(entries: List<Pair<String, Instant>>): String {
        val shown = entries.take(MAX_LOGGED_IDS).joinToString(",") { "${it.first.take(8)}@${it.second}" }
        val more = entries.size - minOf(entries.size, MAX_LOGGED_IDS)
        return "[$shown${if (more > 0) ",…+$more" else ""}]"
    }

    private companion object {
        const val TAG = "SimsliSync"
        const val SKEW_LOG_THRESHOLD_MS = 2_000L
        const val MAX_LOGGED_IDS = 8
        const val WATERMARK_OVERLAP_MS = 1_000L
    }
}
