package net.marvinweber.simsli.domain.usecase.category

import javax.inject.Inject
import net.marvinweber.simsli.data.repository.CategoryRepository
import net.marvinweber.simsli.domain.model.Category

class ReorderCategoriesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    suspend operator fun invoke(
        originalCategories: List<Category>,
        reorderedCategories: List<Category>
    ): Result<Unit> {
        if (originalCategories.map { it.id } == reorderedCategories.map { it.id }) {
            return Result.success(Unit)
        }

        // Check if exactly one item was moved (standard drag-and-drop scenario)
        val movedItem = findSingleMovedItem(originalCategories, reorderedCategories)
        if (movedItem != null) {
            val targetIndex = reorderedCategories.indexOfFirst { it.id == movedItem.id }
            val newSortOrder = computeGapSortOrder(reorderedCategories, targetIndex)
            if (newSortOrder != null) {
                return categoryRepository.updateCategorySortOrder(movedItem.id, newSortOrder)
            }
        }

        // Fallback for collapsed gaps or multi-item shifts: re-space with 1000f increments
        val updates = reorderedCategories.mapIndexed { index, cat ->
            cat.id to ((index + 1) * 1000f)
        }
        return categoryRepository.reorderCategories(updates)
    }

    private fun findSingleMovedItem(original: List<Category>, reordered: List<Category>): Category? {
        if (original.size != reordered.size) return null
        return reordered.firstOrNull { item ->
            val origWithoutItem = original.filter { it.id != item.id }.map { it.id }
            val reorderedWithoutItem = reordered.filter { it.id != item.id }.map { it.id }
            origWithoutItem == reorderedWithoutItem
        }
    }

    private fun computeGapSortOrder(list: List<Category>, targetIndex: Int): Float? {
        if (list.size <= 1) return null
        return when (targetIndex) {
            0 -> list[1].sortOrder - 1000f
            list.lastIndex -> list[list.lastIndex - 1].sortOrder + 1000f
            else -> {
                val prev = list[targetIndex - 1].sortOrder
                val next = list[targetIndex + 1].sortOrder
                val diff = next - prev
                if (diff > 0.001f) prev + diff / 2f else null
            }
        }
    }
}
