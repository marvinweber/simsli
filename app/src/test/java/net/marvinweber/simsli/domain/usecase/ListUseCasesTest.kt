package net.marvinweber.simsli.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import net.marvinweber.simsli.data.repository.CategoryRepository
import net.marvinweber.simsli.data.repository.ItemRepository
import net.marvinweber.simsli.data.repository.ListEntryRepository
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.CategoryFilter
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemMatch
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.ListEntry
import net.marvinweber.simsli.domain.model.StoreCategory
import net.marvinweber.simsli.domain.model.StoreFilter
import net.marvinweber.simsli.domain.usecase.category.ReorderCategoriesUseCase
import net.marvinweber.simsli.domain.usecase.list.FastAddEntryUseCase
import net.marvinweber.simsli.domain.usecase.list.ToggleListEntryDoneUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ListUseCasesTest {

    private class TestListEntryRepository : ListEntryRepository {
        val doneUpdates = mutableMapOf<String, Boolean>()
        val added = mutableListOf<String>()

        override fun getListEntriesByHousehold(householdId: String): Flow<List<ListEntry>> = flowOf(emptyList())
        override fun getListEntriesFiltered(
            householdId: String,
            storeFilter: StoreFilter,
            categoryFilter: CategoryFilter,
            favoriteOnly: Boolean
        ): Flow<List<ListEntry>> = flowOf(emptyList())

        override suspend fun createListEntry(listEntry: ListEntry): Result<ListEntry> = Result.success(listEntry)
        override suspend fun updateListEntry(listEntry: ListEntry): Result<ListEntry> = Result.success(listEntry)
        override suspend fun deleteListEntry(listEntryId: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteListEntries(listEntryIds: List<String>): Result<Unit> = Result.success(Unit)

        override suspend fun addToList(
            householdId: String,
            itemId: String,
            quantity: Double?,
            unit: String?,
            comment: String?
        ): Result<Unit> {
            added.add(itemId)
            return Result.success(Unit)
        }

        override suspend fun updateEntryDetails(
            listEntryId: String,
            quantity: Double?,
            unit: String?,
            comment: String?
        ): Result<Unit> = Result.success(Unit)

        override suspend fun updateListEntryDoneStatus(listEntryId: String, done: Boolean): Result<Unit> {
            doneUpdates[listEntryId] = done
            return Result.success(Unit)
        }
    }

    private class TestItemRepository : ItemRepository {
        val createdItems = mutableListOf<Item>()

        override fun getItemsByHousehold(householdId: String): Flow<List<Item>> = flowOf(emptyList())
        override fun getItemById(itemId: String): Flow<Item?> = flowOf(null)
        override suspend fun createItem(item: Item): Result<Item> {
            val itemWithId = item.copy(id = "item-${createdItems.size + 1}")
            createdItems.add(itemWithId)
            return Result.success(itemWithId)
        }
        override suspend fun updateItem(item: Item): Result<Item> = Result.success(item)
        override suspend fun deleteItem(itemId: String): Result<Unit> = Result.success(Unit)
        override suspend fun getMaxItemSortOrder(householdId: String): Float = 1000f
        override suspend fun updateItemSortOrder(itemId: String, sortOrder: Float): Result<Unit> = Result.success(Unit)
        override suspend fun isItemNameDuplicate(householdId: String, name: String, excludeItemId: String?): Boolean = false
        override suspend fun findDuplicateOrSimilarItem(
            householdId: String,
            name: String,
            excludeItemId: String?
        ): ItemMatch? = null
    }

    private class TestCategoryRepository : CategoryRepository {
        val updatedSortOrders = mutableMapOf<String, Float>()
        val batchReorders = mutableListOf<List<Pair<String, Float>>>()

        override fun getCategoriesByHousehold(householdId: String): Flow<List<Category>> = flowOf(emptyList())
        override fun getStoreCategories(storeId: String): Flow<List<StoreCategory>> = flowOf(emptyList())
        override fun observeStoreCategoriesByHousehold(householdId: String): Flow<List<StoreCategory>> = flowOf(emptyList())
        override suspend fun saveStoreCategories(storeId: String, orderedCategoryIds: List<String>): Result<Unit> = Result.success(Unit)
        override suspend fun getCategoryById(id: String): Flow<Category?> = flowOf(null)
        override suspend fun getMaxCategorySortOrder(householdId: String): Float = 1000f

        override suspend fun createCategory(category: Category): Result<Category> = Result.success(category)
        override suspend fun updateCategory(category: Category): Result<Category> = Result.success(category)
        override suspend fun deleteCategory(categoryId: String): Result<Unit> = Result.success(Unit)

        override suspend fun updateCategorySortOrder(categoryId: String, sortOrder: Float): Result<Unit> {
            updatedSortOrders[categoryId] = sortOrder
            return Result.success(Unit)
        }

        override suspend fun reorderCategories(updates: List<Pair<String, Float>>): Result<Unit> {
            batchReorders.add(updates)
            return Result.success(Unit)
        }
    }

    @Test
    fun `ToggleListEntryDoneUseCase delegates done status to repository`() = runTest {
        val repo = TestListEntryRepository()
        val useCase = ToggleListEntryDoneUseCase(repo)

        val result1 = useCase("entry-1", done = true)
        assertTrue(result1.isSuccess)
        assertEquals(true, repo.doneUpdates["entry-1"])

        val result2 = useCase("entry-1", done = false)
        assertTrue(result2.isSuccess)
        assertEquals(false, repo.doneUpdates["entry-1"])
    }

    @Test
    fun `FastAddEntryUseCase addExisting adds item to list`() = runTest {
        val itemRepo = TestItemRepository()
        val entryRepo = TestListEntryRepository()
        val useCase = FastAddEntryUseCase(itemRepo, entryRepo)

        val result = useCase.addExisting("hh-1", "item-existing")
        assertTrue(result.isSuccess)
        assertEquals(listOf("item-existing"), entryRepo.added)
    }

    @Test
    fun `FastAddEntryUseCase createAndAdd creates item then adds to list`() = runTest {
        val itemRepo = TestItemRepository()
        val entryRepo = TestListEntryRepository()
        val useCase = FastAddEntryUseCase(itemRepo, entryRepo)

        val result = useCase.createAndAdd("hh-1", "Apples", saveToCatalog = true, quantity = 3.0, unit = "kg")
        assertTrue(result.isSuccess)
        val fastAddResult = result.getOrNull()
        assertNotNull(fastAddResult?.item)
        assertEquals("Apples", fastAddResult?.item?.name)
        assertEquals(ItemType.PERMANENT, fastAddResult?.item?.type)
        assertEquals("item-1", fastAddResult?.item?.id)
        assertEquals(listOf("item-1"), entryRepo.added)
    }

    @Test
    fun `ReorderCategoriesUseCase computes gap sort order for single moved item`() = runTest {
        val catRepo = TestCategoryRepository()
        val useCase = ReorderCategoriesUseCase(catRepo)

        val cat1 = Category(id = "cat-1", householdId = "hh-1", name = "Produce", emoji = null, sortOrder = 1000f, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
        val cat2 = Category(id = "cat-2", householdId = "hh-1", name = "Bakery", emoji = null, sortOrder = 2000f, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
        val cat3 = Category(id = "cat-3", householdId = "hh-1", name = "Dairy", emoji = null, sortOrder = 3000f, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)

        val original = listOf(cat1, cat2, cat3)
        // Move cat3 between cat1 and cat2
        val reordered = listOf(cat1, cat3, cat2)

        val result = useCase(original, reordered)
        assertTrue(result.isSuccess)
        // Midpoint between 1000 and 2000 is 1500
        assertEquals(1500f, catRepo.updatedSortOrders["cat-3"])
    }
}
