package net.marvinweber.simsli

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.marvinweber.simsli.data.repository.CategoryRepository
import net.marvinweber.simsli.data.repository.HouseholdRepository
import net.marvinweber.simsli.data.repository.ItemRepository
import net.marvinweber.simsli.data.repository.ItemStoreRepository
import net.marvinweber.simsli.data.repository.ListEntryRepository
import net.marvinweber.simsli.data.repository.StoreGroupRepository
import net.marvinweber.simsli.data.repository.StoreRepository
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.Household
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemMatch
import net.marvinweber.simsli.domain.model.ItemMatchType
import net.marvinweber.simsli.domain.model.ItemStore
import net.marvinweber.simsli.domain.model.ItemStoreGroup
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.ListEntry
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreGroup
import net.marvinweber.simsli.domain.model.StoreSelection
import net.marvinweber.simsli.ui.components.WebTitleFetcher
import net.marvinweber.simsli.ui.screens.item.ItemDetailUiEvent
import net.marvinweber.simsli.ui.screens.item.ItemDetailViewModel
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val household = Household(id = "hh-1", name = "Test", createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private val fakeHouseholdRepo = FakeHouseholdRepository(household)
    private val fakeStoreRepo = FakeStoreRepository()
    private val fakeStoreGroupRepo = FakeStoreGroupRepository()
    private val fakeItemRepo = FakeItemRepository()
    private val fakeItemStoreRepo = FakeItemStoreRepository()
    private val fakeCategoryRepo = FakeCategoryRepository()
    private val fakeListEntryRepo = FakeListEntryRepository()
    private val fakeWebTitleFetcher = WebTitleFetcher(OkHttpClient())

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(itemId: String? = null): ItemDetailViewModel {
        val handle = SavedStateHandle().apply {
            if (itemId != null) set("itemId", itemId)
        }
        return ItemDetailViewModel(
            householdRepository = fakeHouseholdRepo,
            storeRepository = fakeStoreRepo,
            storeGroupRepository = fakeStoreGroupRepo,
            itemRepository = fakeItemRepo,
            itemStoreRepository = fakeItemStoreRepo,
            categoryRepository = fakeCategoryRepo,
            listEntryRepository = fakeListEntryRepo,
            webTitleFetcher = fakeWebTitleFetcher,
            savedStateHandle = handle
        )
    }

    @Test
    fun `saveItem without addToList creates item but does not add to list`() = runTest {
        val viewModel = createViewModel()
        viewModel.uiState.first { it.household != null }

        viewModel.saveItem(
            name = "Milch",
            notes = "",
            type = ItemType.PERMANENT,
            selection = StoreSelection(),
            defaultUnit = "l",
            force = false,
            addToList = false
        )

        assertNotNull(fakeItemRepo.createdItem)
        assertEquals("Milch", fakeItemRepo.createdItem?.name)
        assertTrue(fakeListEntryRepo.addedEntries.isEmpty())
        assertEquals(ItemDetailUiEvent.NavigateBack, viewModel.events.value)
    }

    @Test
    fun `saveItem with addToList creates item and adds entry to list`() = runTest {
        val viewModel = createViewModel()
        viewModel.uiState.first { it.household != null }

        viewModel.saveItem(
            name = "Brot",
            notes = "",
            type = ItemType.PERMANENT,
            selection = StoreSelection(),
            defaultUnit = "pack",
            force = false,
            addToList = true
        )

        assertNotNull(fakeItemRepo.createdItem)
        assertEquals("Brot", fakeItemRepo.createdItem?.name)
        assertEquals(1, fakeListEntryRepo.addedEntries.size)
        val added = fakeListEntryRepo.addedEntries.first()
        assertEquals("hh-1", added.householdId)
        assertEquals(fakeItemRepo.createdItem?.id, added.itemId)
        assertEquals("pack", added.unit)
        assertEquals(ItemDetailUiEvent.NavigateBack, viewModel.events.value)
    }

    @Test
    fun `saveItem with addToList failure reports error and resets saving`() = runTest {
        fakeListEntryRepo.addToListResult = Result.failure(RuntimeException("DB failure"))
        val viewModel = createViewModel()
        viewModel.uiState.first { it.household != null }

        viewModel.saveItem(
            name = "Kaffee",
            notes = "",
            type = ItemType.PERMANENT,
            selection = StoreSelection(),
            force = false,
            addToList = true
        )

        assertNotNull(fakeItemRepo.createdItem)
        assertTrue(viewModel.events.value is ItemDetailUiEvent.ShowError)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `saveItem with duplicate warning triggers warning and confirm respects addToList`() = runTest {
        fakeItemRepo.duplicateMatch = ItemMatch("Milch", ItemMatchType.EXACT)
        val viewModel = createViewModel()
        viewModel.uiState.first { it.household != null }

        viewModel.saveItem(
            name = "Milch",
            notes = "",
            type = ItemType.PERMANENT,
            selection = StoreSelection(),
            force = false,
            addToList = true
        )

        assertTrue(viewModel.events.value is ItemDetailUiEvent.ShowDuplicateWarning)
        assertTrue(fakeListEntryRepo.addedEntries.isEmpty())

        // User confirms warning (force = true, addToList = true)
        viewModel.saveItem(
            name = "Milch",
            notes = "",
            type = ItemType.PERMANENT,
            selection = StoreSelection(),
            force = true,
            addToList = true
        )

        assertNotNull(fakeItemRepo.createdItem)
        assertEquals(1, fakeListEntryRepo.addedEntries.size)
        assertEquals(ItemDetailUiEvent.NavigateBack, viewModel.events.value)
    }

    @Test
    fun `addLink updateLink and removeLink update links state correctly`() = runTest {
        val viewModel = createViewModel()
        viewModel.uiState.first { it.household != null }

        viewModel.addLink("https://store.com")
        var links = viewModel.uiState.value.links
        assertEquals(1, links.size)
        assertEquals("https://store.com", links[0].url)

        // Update url and manual title
        viewModel.updateLink("https://store.com", "https://store.de/shop", "Store Shop")
        links = viewModel.uiState.value.links
        assertEquals(1, links.size)
        assertEquals("https://store.de/shop", links[0].url)
        assertEquals("Store Shop", links[0].title)

        // Remove link
        viewModel.removeLink("https://store.de/shop")
        links = viewModel.uiState.value.links
        assertTrue(links.isEmpty())
    }

    private class FakeHouseholdRepository(private val household: Household?) : HouseholdRepository {
        override fun getHousehold(): Flow<Household?> = flowOf(household)
        override suspend fun createHousehold(name: String): Result<Household> = TODO()
        override suspend fun updateHousehold(household: Household): Result<Household> = TODO()
        override suspend fun deleteHousehold(householdId: String): Result<Unit> = TODO()
        override suspend fun createInviteToken(): Result<String> = TODO()
        override suspend fun joinHousehold(token: String): Result<Unit> = TODO()
        override suspend fun getMembers(householdId: String): Result<List<net.marvinweber.simsli.domain.model.HouseholdMember>> = TODO()
        override suspend fun getMonthlyStats(householdId: String): Result<List<net.marvinweber.simsli.domain.model.MonthlyActivity>> = TODO()
        override suspend fun removeMember(householdId: String, userId: String): Result<Unit> = TODO()
    }

    private class FakeStoreRepository : StoreRepository {
        override fun getStoresByHousehold(householdId: String): Flow<List<Store>> = flowOf(emptyList())
        override suspend fun getMaxStoreSortOrder(householdId: String): Float = 0f
        override suspend fun createStore(store: Store): Result<Store> = Result.success(store)
        override suspend fun updateStore(store: Store): Result<Store> = Result.success(store)
        override suspend fun deleteStore(storeId: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateStoreSortOrder(storeId: String, sortOrder: Float): Result<Unit> = Result.success(Unit)
    }

    private class FakeStoreGroupRepository : StoreGroupRepository {
        override fun getGroupsByHousehold(householdId: String): Flow<List<StoreGroup>> = flowOf(emptyList())
        override suspend fun getMaxSortOrder(householdId: String): Float = 0f
        override suspend fun upsertGroup(group: StoreGroup): Result<StoreGroup> = Result.success(group)
        override suspend fun updateGroupSortOrders(updates: List<Pair<String, Float>>): Result<Unit> = Result.success(Unit)
        override suspend fun deleteGroup(groupId: String): Result<Unit> = Result.success(Unit)
    }

    private class FakeCategoryRepository : CategoryRepository {
        override fun getCategoriesByHousehold(householdId: String): Flow<List<Category>> = flowOf(emptyList())
        override fun getStoreCategories(storeId: String): Flow<List<net.marvinweber.simsli.domain.model.StoreCategory>> = flowOf(emptyList())
        override fun observeStoreCategoriesByHousehold(householdId: String): Flow<List<net.marvinweber.simsli.domain.model.StoreCategory>> = flowOf(emptyList())
        override suspend fun saveStoreCategories(storeId: String, orderedCategoryIds: List<String>): Result<Unit> = Result.success(Unit)
        override suspend fun getCategoryById(id: String): Flow<Category?> = flowOf(null)
        override suspend fun getMaxCategorySortOrder(householdId: String): Float = 0f
        override suspend fun createCategory(category: Category): Result<Category> = Result.success(category)
        override suspend fun updateCategory(category: Category): Result<Category> = Result.success(category)
        override suspend fun deleteCategory(categoryId: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateCategorySortOrder(categoryId: String, sortOrder: Float): Result<Unit> = Result.success(Unit)
        override suspend fun reorderCategories(updates: List<Pair<String, Float>>): Result<Unit> = Result.success(Unit)
    }

    private class FakeItemStoreRepository : ItemStoreRepository {
        override suspend fun saveStoreSelection(itemId: String, selection: StoreSelection): Result<Unit> = Result.success(Unit)
        override suspend fun savePrices(itemId: String, prices: Map<String, Long?>): Result<Unit> = Result.success(Unit)
        override suspend fun getStoreSelection(itemId: String): StoreSelection = StoreSelection()
        override fun observeItemStoresByHousehold(householdId: String): Flow<List<ItemStore>> = flowOf(emptyList())
        override fun observeItemStoreGroupsByHousehold(householdId: String): Flow<List<ItemStoreGroup>> = flowOf(emptyList())
    }

    private class FakeItemRepository : ItemRepository {
        var createdItem: Item? = null
        var duplicateMatch: ItemMatch? = null

        override fun getItemsByHousehold(householdId: String): Flow<List<Item>> = flowOf(emptyList())
        override fun getItemById(itemId: String): Flow<Item?> = flowOf(null)
        override suspend fun getMaxItemSortOrder(householdId: String): Float = 0f
        override suspend fun createItem(item: Item): Result<Item> {
            val itemWithId = item.copy(id = "item-123")
            createdItem = itemWithId
            return Result.success(itemWithId)
        }
        override suspend fun updateItem(item: Item): Result<Item> = Result.success(item)
        override suspend fun deleteItem(itemId: String): Result<Unit> = Result.success(Unit)
        override suspend fun updateItemSortOrder(itemId: String, sortOrder: Float): Result<Unit> = Result.success(Unit)
        override suspend fun findDuplicateOrSimilarItem(
            householdId: String,
            name: String,
            excludeItemId: String?
        ): ItemMatch? = duplicateMatch

        override suspend fun isItemNameDuplicate(householdId: String, name: String, excludeItemId: String?): Boolean =
            duplicateMatch != null
    }

    private class FakeListEntryRepository : ListEntryRepository {
        data class AddedEntry(
            val householdId: String,
            val itemId: String,
            val quantity: Double?,
            val unit: String?,
            val comment: String?
        )

        val addedEntries = mutableListOf<AddedEntry>()
        var addToListResult: Result<Unit> = Result.success(Unit)

        override fun getListEntriesByHousehold(householdId: String): Flow<List<ListEntry>> = flowOf(emptyList())
        override fun getListEntriesFiltered(
            householdId: String,
            storeFilter: net.marvinweber.simsli.domain.model.StoreFilter,
            categoryFilter: net.marvinweber.simsli.domain.model.CategoryFilter,
            favoriteOnly: Boolean
        ): Flow<List<ListEntry>> = flowOf(emptyList())
        override suspend fun createListEntry(listEntry: ListEntry): Result<ListEntry> = Result.success(listEntry)
        override suspend fun updateListEntry(listEntry: ListEntry): Result<ListEntry> = Result.success(listEntry)
        override suspend fun deleteListEntry(listEntryId: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteListEntries(listEntryIds: List<String>): Result<Unit> = Result.success(Unit)
        override suspend fun updateListEntryDoneStatus(listEntryId: String, done: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun addToList(
            householdId: String,
            itemId: String,
            quantity: Double?,
            unit: String?,
            comment: String?
        ): Result<Unit> {
            if (addToListResult.isSuccess) {
                addedEntries.add(AddedEntry(householdId, itemId, quantity, unit, comment))
            }
            return addToListResult
        }
        override suspend fun updateEntryDetails(
            listEntryId: String,
            quantity: Double?,
            unit: String?,
            comment: String?
        ): Result<Unit> = Result.success(Unit)
    }
}
