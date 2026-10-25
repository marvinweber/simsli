package net.marvinweber.simsli.data.sync.pipeline

import kotlinx.coroutines.CancellationException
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
import net.marvinweber.simsli.data.local.entity.DbOutboxEntry
import net.marvinweber.simsli.data.local.entity.DbSyncState
import net.marvinweber.simsli.data.remote.mapper.toDto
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
import net.marvinweber.simsli.data.sync.SyncContract
import net.marvinweber.simsli.data.sync.SyncDiagnostics
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OutboxPusher @Inject constructor(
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
    private val remoteDataSource: SimsliRemoteDataSource,
    private val diag: SyncDiagnostics
) {
    suspend fun enqueueInitialUploadIfNeeded() {
        if (syncStateDao.get(SyncContract.KEY_INITIAL_UPLOAD_DONE) != null ||
            syncStateDao.get(SyncContract.TABLE_ITEMS) != null
        ) {
            return
        }

        val household = householdDao.getHouseholdOnce() ?: return

        diag.d(TAG, "Initial upload: enqueuing all local rows")
        var enqueued = 0

        val pendingCategories = outboxDao.getPendingEntityIds(SyncContract.ENTITY_CATEGORY).toSet()
        categoryDao.getAllIncludingDeleted(household.id)
            .filter { it.id !in pendingCategories }
            .forEach { outboxDao.enqueue(upsertEntry(SyncContract.ENTITY_CATEGORY, it.id)); enqueued++ }

        val pendingStores = outboxDao.getPendingEntityIds(SyncContract.ENTITY_STORE).toSet()
        storeDao.getAllIncludingDeleted(household.id)
            .filter { it.id !in pendingStores }
            .forEach { outboxDao.enqueue(upsertEntry(SyncContract.ENTITY_STORE, it.id)); enqueued++ }

        val pendingStoreGroups = outboxDao.getPendingEntityIds(SyncContract.ENTITY_STORE_GROUP).toSet()
        storeGroupDao.getAllIncludingDeleted(household.id)
            .filter { it.id !in pendingStoreGroups }
            .forEach { outboxDao.enqueue(upsertEntry(SyncContract.ENTITY_STORE_GROUP, it.id)); enqueued++ }

        val pendingItems = outboxDao.getPendingEntityIds(SyncContract.ENTITY_ITEM).toSet()
        itemDao.getAllIncludingDeleted(household.id)
            .filter { it.id !in pendingItems }
            .forEach { outboxDao.enqueue(upsertEntry(SyncContract.ENTITY_ITEM, it.id)); enqueued++ }

        val pendingEntries = outboxDao.getPendingEntityIds(SyncContract.ENTITY_LIST_ENTRY).toSet()
        listEntryDao.getAllByHousehold(household.id)
            .filter { it.id !in pendingEntries }
            .forEach { outboxDao.enqueue(upsertEntry(SyncContract.ENTITY_LIST_ENTRY, it.id)); enqueued++ }

        val pendingItemStores = outboxDao.getPendingEntityIds(SyncContract.ENTITY_ITEM_STORE).toSet()
        itemStoreDao.getAllForHousehold(household.id)
            .filter { SyncContract.itemStoreEntityId(it.itemId, it.storeId) !in pendingItemStores }
            .forEach {
                outboxDao.enqueue(
                    upsertEntry(
                        SyncContract.ENTITY_ITEM_STORE,
                        SyncContract.itemStoreEntityId(it.itemId, it.storeId)
                    )
                )
                enqueued++
            }

        val pendingStoreCategories = outboxDao.getPendingEntityIds(SyncContract.ENTITY_STORE_CATEGORY).toSet()
        storeCategoryDao.getAllForHousehold(household.id)
            .filter { SyncContract.storeCategoryEntityId(it.storeId, it.categoryId) !in pendingStoreCategories }
            .forEach {
                outboxDao.enqueue(
                    upsertEntry(
                        SyncContract.ENTITY_STORE_CATEGORY,
                        SyncContract.storeCategoryEntityId(it.storeId, it.categoryId)
                    )
                )
                enqueued++
            }

        val pendingItemStoreGroups = outboxDao.getPendingEntityIds(SyncContract.ENTITY_ITEM_STORE_GROUP).toSet()
        itemStoreGroupDao.getAllForHousehold(household.id)
            .filter { SyncContract.itemStoreGroupEntityId(it.itemId, it.groupId) !in pendingItemStoreGroups }
            .forEach {
                outboxDao.enqueue(
                    upsertEntry(
                        SyncContract.ENTITY_ITEM_STORE_GROUP,
                        SyncContract.itemStoreGroupEntityId(it.itemId, it.groupId)
                    )
                )
                enqueued++
            }

        diag.d(TAG, "Initial upload: enqueued $enqueued rows")
        syncStateDao.upsert(DbSyncState(SyncContract.KEY_INITIAL_UPLOAD_DONE, Instant.now()))
    }

    suspend fun flushOutbox(userId: String) {
        val entries = outboxDao.getAll().sortedWith(
            compareBy(
                { entityTypeDependencyRank(it.entityType) },
                { it.id }
            )
        )
        if (entries.isEmpty()) return

        val household = householdDao.getHouseholdOnce() ?: return

        val stores = mutableListOf<StoreDto>()
        val storeGroups = mutableListOf<StoreGroupDto>()
        val categories = mutableListOf<CategoryDto>()
        val storeCategories = mutableListOf<StoreCategoryDto>()
        val items = mutableListOf<ItemDto>()
        val itemStores = mutableListOf<ItemStoreDto>()
        val itemStoreGroups = mutableListOf<ItemStoreGroupDto>()
        val listEntries = mutableListOf<ListEntryDto>()
        val deletedStores = mutableListOf<String>()
        val deletedCategories = mutableListOf<String>()
        val deletedItems = mutableListOf<String>()
        val deletedEntries = mutableListOf<String>()
        val deletedItemStores = mutableListOf<String>()
        val deletedStoreCategories = mutableListOf<String>()
        val deletedItemStoreGroups = mutableListOf<String>()
        var hhDto: HouseholdDto? = null

        for (entry in entries) {
            when (entry.entityType) {
                SyncContract.ENTITY_HOUSEHOLD -> {
                    val local = householdDao.getHouseholdByIdIncludingDeleted(entry.entityId)
                    if (local != null) hhDto = local.toDto()
                }
                SyncContract.ENTITY_STORE -> {
                    val local = storeDao.getByIdIncludingDeleted(entry.entityId)
                    if (local != null) stores.add(local.toDto())
                }
                SyncContract.ENTITY_STORE_GROUP -> {
                    val local = storeGroupDao.getByIdIncludingDeleted(entry.entityId)
                    if (local != null) storeGroups.add(local.toDto())
                }
                SyncContract.ENTITY_CATEGORY -> {
                    val local = categoryDao.getByIdIncludingDeleted(entry.entityId)
                    if (local != null) categories.add(local.toDto())
                }
                SyncContract.ENTITY_ITEM -> {
                    val local = itemDao.getByIdIncludingDeleted(entry.entityId)
                    if (local != null) items.add(local.toDto())
                }
                SyncContract.ENTITY_LIST_ENTRY -> {
                    val local = listEntryDao.getListEntryOnce(entry.entityId)
                    if (local != null) {
                        listEntries.add(local.toDto(fallbackCreatedBy = userId))
                    } else {
                        deletedEntries.add(entry.entityId)
                    }
                }
                SyncContract.ENTITY_ITEM_STORE -> {
                    val (itemId, storeId) = SyncContract.parseItemStoreEntityId(entry.entityId) ?: continue
                    val local = itemStoreDao.getOnce(itemId, storeId)
                    if (local != null) {
                        itemStores.add(local.toDto())
                    } else {
                        deletedItemStores.add(entry.entityId)
                    }
                }
                SyncContract.ENTITY_STORE_CATEGORY -> {
                    val (storeId, categoryId) = SyncContract.parseStoreCategoryEntityId(entry.entityId) ?: continue
                    val local = storeCategoryDao.getOnce(storeId, categoryId)
                    if (local != null) {
                        storeCategories.add(local.toDto())
                    } else {
                        deletedStoreCategories.add(entry.entityId)
                    }
                }
                SyncContract.ENTITY_ITEM_STORE_GROUP -> {
                    val (itemId, groupId) = SyncContract.parseItemStoreGroupEntityId(entry.entityId) ?: continue
                    val local = itemStoreGroupDao.getOnce(itemId, groupId)
                    if (local != null) {
                        itemStoreGroups.add(local.toDto())
                    } else {
                        deletedItemStoreGroups.add(entry.entityId)
                    }
                }
            }
        }

        diag.d(
            TAG,
            "Outbox: flushing ${entries.size} entries " +
                describeDtos(items.map { it.id to it.updatedAt.toInstantSafe() }, "item") +
                describeDtos(listEntries.map { it.id to it.updatedAt.toInstantSafe() }, "entry") +
                describeDtos(stores.map { it.id to it.updatedAt.toInstantSafe() }, "store") +
                describeDtos(storeGroups.map { it.id to it.updatedAt.toInstantSafe() }, "store_group") +
                describeDtos(categories.map { it.id to it.updatedAt.toInstantSafe() }, "category") +
                describeDtos(itemStores.map { it.itemId + ":" + it.storeId to it.createdAt.toInstantSafe() }, "item_store") +
                describeDtos(itemStoreGroups.map { it.itemId + ":" + it.groupId to Instant.EPOCH }, "item_store_group") +
                describeDtos(storeCategories.map { it.storeId + ":" + it.categoryId to Instant.EPOCH }, "store_category") +
                (if (hhDto != null) " household@${hhDto.updatedAt}" else "") +
                (if (deletedEntries.isNotEmpty()) " deletes=${deletedEntries.size}" else "") +
                (if (deletedItems.isNotEmpty()) " deleted_items=${deletedItems.size}" else "") +
                (if (deletedStores.isNotEmpty()) " deleted_stores=${deletedStores.size}" else "") +
                (if (deletedCategories.isNotEmpty()) " deleted_categories=${deletedCategories.size}" else "") +
                (if (deletedItemStores.isNotEmpty()) " deleted_item_stores=${deletedItemStores.size}" else "") +
                (if (deletedStoreCategories.isNotEmpty()) " deleted_store_categories=${deletedStoreCategories.size}" else "") +
                (if (deletedItemStoreGroups.isNotEmpty()) " deleted_item_store_groups=${deletedItemStoreGroups.size}" else "")
        )

        val req = FlushRequestDto(
            householdId = household.id,
            household = hhDto,
            stores = stores.ifEmpty { null },
            storeGroups = storeGroups.ifEmpty { null },
            categories = categories.ifEmpty { null },
            storeCategories = storeCategories.ifEmpty { null },
            items = items.ifEmpty { null },
            itemStores = itemStores.ifEmpty { null },
            itemStoreGroups = itemStoreGroups.ifEmpty { null },
            listEntries = listEntries.ifEmpty { null },
            deletedStores = deletedStores.ifEmpty { null },
            deletedCategories = deletedCategories.ifEmpty { null },
            deletedItems = deletedItems.ifEmpty { null },
            deletedEntries = deletedEntries.ifEmpty { null },
            deletedItemStores = deletedItemStores.ifEmpty { null },
            deletedStoreCategories = deletedStoreCategories.ifEmpty { null },
            deletedItemStoreGroups = deletedItemStoreGroups.ifEmpty { null }
        )

        try {
            remoteDataSource.flush(req)
            for (entry in entries) {
                outboxDao.delete(entry.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            for (entry in entries) {
                outboxDao.incrementAttempts(entry.id)
            }
            throw IllegalStateException("Outbox flush failed (${e.javaClass.simpleName}): ${e.message}", e)
        }
    }

    private fun upsertEntry(entityType: String, entityId: String) = DbOutboxEntry(
        entityType = entityType,
        entityId = entityId,
        operation = SyncContract.OP_UPSERT,
        createdAt = Instant.now()
    )

    private fun entityTypeDependencyRank(entityType: String): Int = when (entityType) {
        SyncContract.ENTITY_HOUSEHOLD -> 0
        SyncContract.ENTITY_STORE -> 1
        SyncContract.ENTITY_CATEGORY -> 1
        SyncContract.ENTITY_STORE_GROUP -> 1
        SyncContract.ENTITY_ITEM -> 2
        SyncContract.ENTITY_LIST_ENTRY -> 3
        SyncContract.ENTITY_ITEM_STORE -> 3
        SyncContract.ENTITY_STORE_CATEGORY -> 3
        SyncContract.ENTITY_ITEM_STORE_GROUP -> 3
        else -> 4
    }

    private fun describeDtos(rows: List<Pair<String, Instant>>, label: String): String =
        if (rows.isEmpty()) "" else " $label=${formatEntries(rows)}"

    private fun formatEntries(entries: List<Pair<String, Instant>>): String {
        val shown = entries.take(MAX_LOGGED_IDS).joinToString(",") { "${it.first.take(8)}@${it.second}" }
        val more = entries.size - minOf(entries.size, MAX_LOGGED_IDS)
        return "[$shown${if (more > 0) ",…+$more" else ""}]"
    }

    private fun String.toInstantSafe(): Instant = try {
        Instant.parse(this)
    } catch (_: Exception) {
        Instant.EPOCH
    }

    private companion object {
        const val TAG = "SimsliSync"
        const val MAX_LOGGED_IDS = 8
    }
}
