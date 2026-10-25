package net.marvinweber.simsli.data.sync.pipeline

import net.marvinweber.simsli.data.local.SimsliDatabase
import net.marvinweber.simsli.data.local.dao.ItemDao
import net.marvinweber.simsli.data.local.dao.ListEntryDao
import net.marvinweber.simsli.data.local.dao.OutboxDao
import net.marvinweber.simsli.data.local.entity.DbOutboxEntry
import net.marvinweber.simsli.data.sync.SyncContract
import net.marvinweber.simsli.data.sync.SyncDiagnostics
import net.marvinweber.simsli.domain.model.ItemType
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EntryGarbageCollector @Inject constructor(
    private val db: SimsliDatabase,
    private val listEntryDao: ListEntryDao,
    private val itemDao: ItemDao,
    private val outboxDao: OutboxDao,
    private val diag: SyncDiagnostics
) {
    suspend fun gcExpiredEntries() {
        // LIST-9: prune seen-markers whose entries were hard-deleted (sync pull or GC).
        // Runs even when nothing expired — pull-deletes orphan rows too.
        db.seenListEntryDao().deleteOrphaned()

        val cutoff = Instant.now().minus(SyncContract.RECENTLY_CHECKED_TTL)
        val expired = listEntryDao.getExpiredDoneEntries(cutoff)
        if (expired.isEmpty()) return

        diag.d(TAG, "GC: removing ${expired.size} expired entries (cutoff=$cutoff)")

        val now = Instant.now()
        for (entry in expired) {
            listEntryDao.delete(entry.id)
            outboxDao.enqueue(
                DbOutboxEntry(
                    entityType = SyncContract.ENTITY_LIST_ENTRY,
                    entityId = entry.id,
                    operation = SyncContract.OP_DELETE,
                    createdAt = now
                )
            )

            val item = itemDao.getByIdIncludingDeleted(entry.itemId)
            if (item != null && item.deletedAt == null && item.type == ItemType.ONE_TIME) {
                itemDao.delete(item.id, now)
                outboxDao.enqueue(
                    DbOutboxEntry(
                        entityType = SyncContract.ENTITY_ITEM,
                        entityId = item.id,
                        operation = SyncContract.OP_UPSERT,
                        createdAt = now
                    )
                )
            }
        }
    }

    private companion object {
        const val TAG = "SimsliSync"
    }
}
