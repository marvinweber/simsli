package net.marvinweber.simsli.domain.usecase.list

import java.time.Instant
import javax.inject.Inject
import net.marvinweber.simsli.data.repository.ItemRepository
import net.marvinweber.simsli.data.repository.ListEntryRepository
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemType

data class FastAddResult(
    val item: Item?
)

class FastAddEntryUseCase @Inject constructor(
    private val itemRepository: ItemRepository,
    private val listEntryRepository: ListEntryRepository
) {
    suspend fun addExisting(
        householdId: String,
        itemId: String,
        quantity: Double? = null,
        unit: String? = null,
        comment: String? = null
    ): Result<FastAddResult> {
        return listEntryRepository.addToList(householdId, itemId, quantity, unit, comment)
            .map { FastAddResult(item = null) }
    }

    suspend fun createAndAdd(
        householdId: String,
        name: String,
        saveToCatalog: Boolean,
        quantity: Double? = null,
        unit: String? = null,
        comment: String? = null
    ): Result<FastAddResult> {
        val item = Item(
            id = "",
            householdId = householdId,
            name = name,
            notes = null,
            type = if (saveToCatalog) ItemType.PERMANENT else ItemType.ONE_TIME,
            defaultUnit = if (saveToCatalog) unit?.ifBlank { null } else null,
            sortOrder = itemRepository.getMaxItemSortOrder(householdId) + 1f,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH
        )
        return itemRepository.createItem(item).fold(
            onSuccess = { created ->
                listEntryRepository.addToList(
                    householdId = householdId,
                    itemId = created.id,
                    quantity = quantity,
                    unit = unit?.ifBlank { null },
                    comment = comment?.ifBlank { null }
                ).map { FastAddResult(item = created) }
            },
            onFailure = { Result.failure(it) }
        )
    }
}
