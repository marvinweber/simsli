package net.marvinweber.simsli.ui.screens.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.components.CategorySectionHeader
import net.marvinweber.simsli.ui.components.EntryDetailsSheet
import net.marvinweber.simsli.ui.components.SimsliSearchTopAppBar
import net.marvinweber.simsli.ui.resolve
import net.marvinweber.simsli.ui.screens.list.components.ActiveListEntryRow
import net.marvinweber.simsli.ui.screens.list.components.AddItemsSheet
import net.marvinweber.simsli.ui.screens.list.components.EmptyListView
import net.marvinweber.simsli.ui.screens.list.components.ListFilterBar
import net.marvinweber.simsli.ui.screens.list.components.LoadingView
import net.marvinweber.simsli.ui.screens.list.components.RecentlyCheckedRow
import net.marvinweber.simsli.ui.screens.list.components.SearchSuggestionsRow

/**
 * The shopping list tab: active entries on top, "Recently checked" below.
 * Entries checked off stay here (undo-able) until garbage collection removes
 * them everywhere after the TTL.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListTabContent(
    onNavigateToItemDetail: (String?) -> Unit,
    onNavigateToItemPrices: (String) -> Unit = {},
    isSyncing: Boolean = false,
    isOffline: Boolean = false,
    hasPendingWrites: Boolean = false,
    householdIcon: String? = null,
    householdName: String? = null,
    onNavigateToSettings: () -> Unit = {},
    viewModel: ListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val storeFilter by viewModel.storeFilter.collectAsState()
    val categoryFilter by viewModel.categoryFilter.collectAsState()
    val favoriteFilter by viewModel.favoriteFilter.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboard = LocalSoftwareKeyboardController.current

    // LIST-9: dots stay for the whole visit and clear once the list stops being
    // the active view — tab switch/push away (dispose) or app to background (pause).
    DisposableEffect(Unit) {
        onDispose { viewModel.markNewEntriesSeen() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.markNewEntriesSeen()
    }

    // Top-bar search state (SEARCH-1): hoisted + saveable so it survives tab switches.
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(searchQuery) { viewModel.setSearchQuery(searchQuery) }

    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
        viewModel.clearSearchQuery()
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        var snackbarJob: Job? = null
        viewModel.events.collect { event ->
            when (event) {
                is ListUiEvent.ShowError -> {
                    snackbarJob?.cancel()
                    snackbarJob = launch {
                        snackbarHostState.showSnackbar(
                            message = event.message.resolve(context),
                            withDismissAction = true,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
                is ListUiEvent.ItemCompleted -> {
                    snackbarJob?.cancel()
                    snackbarJob = launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.list_entry_completed, event.itemName),
                            actionLabel = context.getString(R.string.common_revert),
                            withDismissAction = true,
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.revertItemDone(event.entryId)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SimsliSearchTopAppBar(
                title = stringResource(R.string.app_name),
                isSyncing = isSyncing,
                isOffline = isOffline,
                hasPendingWrites = hasPendingWrites,
                isSearchActive = isSearchActive,
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSearchClick = { isSearchActive = true },
                onCloseSearch = { closeSearch() },
                searchPlaceholder = stringResource(R.string.list_search_placeholder),
                householdIcon = householdIcon,
                householdName = householdName,
                onHouseholdClick = onNavigateToSettings
            )
        },
        bottomBar = {
            ListFilterBar(
                stores = uiState.stores,
                storeGroups = uiState.storeGroups,
                categories = uiState.categories,
                storeFilter = storeFilter,
                categoryFilter = categoryFilter,
                favoriteFilter = favoriteFilter,
                hasSearchQuery = searchQuery.isNotEmpty(),
                onStoreFilterSelected = viewModel::selectFilter,
                onCategoryFilterSelected = viewModel::selectCategoryFilter,
                onToggleFavoriteFilter = viewModel::toggleFavoriteFilter,
                onAddClick = viewModel::onAddClick,
                onResetFilters = {
                    viewModel.clearFilters()
                    closeSearch()
                }
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 8.dp),
                snackbar = { data ->
                    SwipeToDismissBox(
                        state = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value != SwipeToDismissBoxValue.Settled) {
                                    data.dismiss()
                                    true
                                } else {
                                    false
                                }
                            }
                        ),
                        backgroundContent = {},
                        enableDismissFromStartToEnd = true,
                        enableDismissFromEndToStart = true
                    ) {
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = MaterialTheme.colorScheme.primary,
                            actionContentColor = MaterialTheme.colorScheme.primary,
                            dismissActionContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isSyncing,
            onRefresh = viewModel::refresh,
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = isSyncing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (uiState.isLoading) {
                    LoadingView()
                } else if (uiState.activeEntries.isEmpty() && uiState.recentlyChecked.isEmpty()) {
                    if (uiState.searchSuggestions.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            item(key = "search_suggestions") {
                                SearchSuggestionsRow(
                                    suggestions = uiState.searchSuggestions,
                                    onItemClick = { suggestion ->
                                        keyboard?.hide()
                                        viewModel.onSearchSuggestionClick(suggestion.item)
                                    }
                                )
                            }
                            item(key = "no_matches_hint") {
                                Text(
                                    text = stringResource(R.string.list_no_matches_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    } else {
                        EmptyListView(searchQuery = uiState.searchQuery.ifBlank { null })
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        if (uiState.searchSuggestions.isNotEmpty()) {
                            item(key = "search_suggestions") {
                                SearchSuggestionsRow(
                                    suggestions = uiState.searchSuggestions,
                                    onItemClick = { suggestion ->
                                        keyboard?.hide()
                                        viewModel.onSearchSuggestionClick(suggestion.item)
                                    }
                                )
                            }
                        }
                        uiState.activeGroups.forEach { group ->
                            item(key = "category_header_${group.key}") {
                                CategorySectionHeader(
                                    title = if (group.isImplicit) stringResource(R.string.category_uncategorized) else group.title,
                                    emoji = group.emoji,
                                    isImplicit = group.isImplicit,
                                    modifier = Modifier.animateItem()
                                )
                            }
                            itemsIndexed(group.entries, key = { _, it -> it.listEntry.id }) { index, entryItem ->
                                Column(modifier = Modifier.animateItem()) {
                                    ActiveListEntryRow(
                                        listEntryItem = entryItem,
                                        isCompleting = entryItem.listEntry.id in uiState.completingEntryIds,
                                        onToggleDone = { viewModel.onToggleItemDone(entryItem.listEntry.id) },
                                        onClick = { viewModel.onEntryClick(entryItem.listEntry.id) }
                                    )
                                    if (index < group.entries.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            thickness = 0.5.dp
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.recentlyChecked.isNotEmpty()) {
                            item(key = "recently_checked_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .padding(start = 16.dp, end = 12.dp, top = 20.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.list_recently_checked),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        onClick = viewModel::clearRecentlyChecked,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.common_clear),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                            itemsIndexed(uiState.recentlyChecked, key = { _, it -> "done_${it.listEntry.id}" }) { index, entryItem ->
                                Column(modifier = Modifier.animateItem()) {
                                    RecentlyCheckedRow(
                                        listEntryItem = entryItem,
                                        onToggleDone = { viewModel.onToggleItemDone(entryItem.listEntry.id) },
                                        onClick = { viewModel.onEntryClick(entryItem.listEntry.id) }
                                    )
                                    if (index < uiState.recentlyChecked.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                            thickness = 0.5.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isAddSheetOpen) {
            AddItemsSheet(
                uiState = uiState,
                onQueryChange = viewModel::onAddQueryChange,
                onSuggestionClick = viewModel::onSuggestionClick,
                onSelectNew = viewModel::onSelectNew,
                onBackToSearch = viewModel::backToSearch,
                onAdd = { saveToCatalog, quantity, unit, comment, closeAfter ->
                    viewModel.addSelected(saveToCatalog, quantity, unit, comment, closeAfter)
                },
                onAddAndEdit = { quantity, unit, comment ->
                    viewModel.addAndEditInCatalog(quantity, unit, comment, onNavigateToItemDetail)
                },
                onOpenItemDetails = (uiState.addSelection as? AddSelection.Existing)
                    ?.item?.id?.takeIf { it.isNotBlank() }
                    ?.let { id -> { onNavigateToItemDetail(id) } },
                onDismiss = viewModel::dismissAddSheet
            )
        }

        uiState.editingEntry?.let { entryItem ->
            EntryDetailsSheet(
                title = entryItem.item?.name ?: stringResource(R.string.common_unknown_item),
                stateKey = entryItem.listEntry.id,
                quantity = entryItem.listEntry.quantity,
                unit = entryItem.listEntry.unit,
                comment = entryItem.listEntry.comment,
                note = entryItem.item?.notes,
                links = entryItem.item?.links ?: emptyList(),
                priceComparison = entryItem.priceComparison,
                saveButtonText = if (entryItem.listEntry.done) stringResource(R.string.common_add_to_list) else stringResource(R.string.common_save),
                onSave = { quantity, unit, comment ->
                    viewModel.saveEntryDetails(entryItem.listEntry.id, quantity, unit, comment)
                },
                onRemove = { viewModel.removeEntry(entryItem.listEntry.id) },
                onOpenItemDetails = entryItem.item?.id?.takeIf { it.isNotBlank() }
                    ?.let { id -> { onNavigateToItemDetail(id) } },
                onOpenItemPrices = entryItem.item?.id?.takeIf { it.isNotBlank() }
                    ?.let { id ->
                        {
                            viewModel.dismissEntryEditor()
                            onNavigateToItemPrices(id)
                        }
                    },
                onDismiss = viewModel::dismissEntryEditor
            )
        }
    }
}
