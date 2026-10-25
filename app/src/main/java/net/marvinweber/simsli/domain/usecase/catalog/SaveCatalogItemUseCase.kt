package net.marvinweber.simsli.domain.usecase.catalog

import java.time.Instant
import javax.inject.Inject
import net.marvinweber.simsli.data.repository.ItemRepository
import net.marvinweber.simsli.data.repository.ItemStoreRepository
import net.marvinweber.simsli.data.repository.ListEntryRepository
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemLink
import net.marvinweber.simsli.domain.model.ItemMatchType
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.StoreSelection
import net.marvinweber.simsli.ui.screens.item.PriceEdits

sealed class SaveCatalogItemResult {
    data class Success(val item: Item) : SaveCatalogItemResult()
    data class DuplicateWarning(val matchedName: String, val matchType: ItemMatchType) : SaveCatalogItemResult()
    data class Failure(val error: Throwable) : SaveCatalogItemResult()
}

class SaveCatalogItemUseCase @Inject constructor(
    private val itemRepository: ItemRepository,
    private val itemStoreRepository: ItemStoreRepository,
    private val listEntryRepository: ListEntryRepository
) {
    suspend operator fun invoke(
        householdId: String,
        existingItem: Item?,
        name: String,
        notes: String?,
        type: ItemType,
        categoryId: String?,
        defaultUnit: String?,
        selection: StoreSelection,
        existingSelection: StoreSelection = StoreSelection(),
        links: List<ItemLink> = emptyList(),
        priceEdits: PriceEdits = PriceEdits(),
        force: Boolean = false,
        addToList: Boolean = false
    ): SaveCatalogItemResult {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            return SaveCatalogItemResult.Failure(IllegalArgumentException("Name cannot be empty"))
        }

        if (!force) {
            val match = itemRepository.findDuplicateOrSimilarItem(
                householdId = householdId,
                name = trimmedName,
                excludeItemId = existingItem?.id
            )
            if (match != null) {
                return SaveCatalogItemResult.DuplicateWarning(
                    matchedName = match.matchedName,
                    matchType = match.type
                )
            }
        }

        val trimmedUnit = defaultUnit?.trim()?.ifBlank { null }
        val trimmedNotes = notes?.trim()?.ifBlank { null }

        if (existingItem == null) {
            val item = Item(
                id = "",
                householdId = householdId,
                name = trimmedName,
                notes = trimmedNotes,
                type = type,
                categoryId = categoryId,
                defaultUnit = trimmedUnit,
                referenceSize = priceEdits.effectiveReferenceSize(null),
                sortOrder = itemRepository.getMaxItemSortOrder(householdId) + 1f,
                links = links,
                createdAt = Instant.EPOCH,
                updatedAt = Instant.EPOCH
            )
            val createResult = itemRepository.createItem(item)
            val created = createResult.getOrElse {
                return SaveCatalogItemResult.Failure(it)
            }

            if (selection != StoreSelection()) {
                val storeResult = itemStoreRepository.saveStoreSelection(created.id, selection)
                if (storeResult.isFailure) {
                    return SaveCatalogItemResult.Failure(storeResult.exceptionOrNull() ?: Exception("Failed to save store selection"))
                }
            }

            if (priceEdits.prices.isNotEmpty()) {
                val priceResult = itemStoreRepository.savePrices(created.id, priceEdits.prices)
                if (priceResult.isFailure) {
                    return SaveCatalogItemResult.Failure(priceResult.exceptionOrNull() ?: Exception("Failed to save prices"))
                }
            }

            if (addToList) {
                val addResult = listEntryRepository.addToList(
                    householdId = householdId,
                    itemId = created.id,
                    unit = trimmedUnit
                )
                if (addResult.isFailure) {
                    return SaveCatalogItemResult.Failure(addResult.exceptionOrNull() ?: Exception("Failed to add to list"))
                }
            }

            return SaveCatalogItemResult.Success(created)
        } else {
            val updatedItem = existingItem.copy(
                name = trimmedName,
                notes = trimmedNotes,
                type = type,
                categoryId = categoryId,
                defaultUnit = trimmedUnit,
                referenceSize = priceEdits.effectiveReferenceSize(existingItem.referenceSize),
                links = links
            )
            val updateResult = itemRepository.updateItem(updatedItem)
            val updated = updateResult.getOrElse {
                return SaveCatalogItemResult.Failure(it)
            }

            if (selection != existingSelection) {
                val storeResult = itemStoreRepository.saveStoreSelection(existingItem.id, selection)
                if (storeResult.isFailure) {
                    return SaveCatalogItemResult.Failure(storeResult.exceptionOrNull() ?: Exception("Failed to save store selection"))
                }
            }

            if (priceEdits.prices.isNotEmpty()) {
                val priceResult = itemStoreRepository.savePrices(existingItem.id, priceEdits.prices)
                if (priceResult.isFailure) {
                    return SaveCatalogItemResult.Failure(priceResult.exceptionOrNull() ?: Exception("Failed to save prices"))
                }
            }

            return SaveCatalogItemResult.Success(updated)
        }
    }
}
