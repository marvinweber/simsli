package net.marvinweber.simsli.domain.usecase.catalog

import javax.inject.Inject
import net.marvinweber.simsli.data.repository.ItemRepository

class DeleteCatalogItemUseCase @Inject constructor(
    private val itemRepository: ItemRepository
) {
    suspend operator fun invoke(itemId: String): Result<Unit> {
        return itemRepository.deleteItem(itemId)
    }
}
