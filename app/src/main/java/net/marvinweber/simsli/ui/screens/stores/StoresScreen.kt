package net.marvinweber.simsli.ui.screens.stores

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.screens.stores.components.StoresList
import net.marvinweber.simsli.ui.screens.stores.dialogs.AddStoreDialog
import net.marvinweber.simsli.ui.screens.stores.dialogs.DeleteGroupDialog
import net.marvinweber.simsli.ui.screens.stores.dialogs.DeleteStoreDialog
import net.marvinweber.simsli.ui.screens.stores.dialogs.GroupDialog
import net.marvinweber.simsli.ui.screens.stores.dialogs.StoreEditDialog

/**
 * The Stores sub-tab of the Catalog tab (STORE-7): store groups as draggable
 * sections with their member stores nested, ungrouped stores below. Owns its
 * own Scaffold so the add FAB and dialogs stay self-contained; the title
 * lives in the Catalog tab row, not here.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StoresTabContent(
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    viewModel: StoresViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val events by viewModel.events.collectAsState()
    // Re-sync the ViewModel whenever this sub-tab enters composition so a restored
    // query (e.g. after switching bottom tabs) filters again.
    LaunchedEffect(searchQuery) { viewModel.setSearchQuery(searchQuery) }
    val isFiltering = uiState.searchQuery.isNotBlank()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingStoreId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    var showAddGroupDialog by rememberSaveable { mutableStateOf(false) }
    var editingGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteGroup by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }

    events?.let { event ->
        when (event) {
            is StoresUiEvent.ShowError -> {
                // TODO: Show error snackbar
                viewModel.onEventConsumed()
            }
            is StoresUiEvent.ConfirmDeleteStore -> {
                pendingDelete = event.storeId to event.storeName
                viewModel.onEventConsumed()
            }
            is StoresUiEvent.ConfirmDeleteGroup -> {
                pendingDeleteGroup = event.groupId to event.groupName
                viewModel.onEventConsumed()
            }
        }
    }

    if (pendingDelete != null) {
        DeleteStoreDialog(
            storeName = pendingDelete!!.second,
            onConfirm = {
                viewModel.confirmDeleteStore(pendingDelete!!.first)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (pendingDeleteGroup != null) {
        DeleteGroupDialog(
            groupName = pendingDeleteGroup!!.second,
            onConfirm = {
                viewModel.confirmDeleteGroup(pendingDeleteGroup!!.first)
                pendingDeleteGroup = null
            },
            onDismiss = { pendingDeleteGroup = null }
        )
    }

    if (showAddDialog) {
        AddStoreDialog(
            groupOptions = uiState.storeGroups,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, groupId ->
                viewModel.createStore(name, groupId)
                showAddDialog = false
            }
        )
    }

    val editingStore = uiState.stores.firstOrNull { it.id == editingStoreId }
    if (editingStore != null) {
        val initialStoreCategoryIds = remember(editingStore.id, uiState.storeCategoriesByStoreId) {
            uiState.storeCategoriesByStoreId[editingStore.id]?.map { it.categoryId } ?: emptyList()
        }
        StoreEditDialog(
            store = editingStore,
            groupOptions = uiState.storeGroups,
            householdCategories = uiState.categories,
            initialStoreCategoryIds = initialStoreCategoryIds,
            onDismiss = { editingStoreId = null },
            onConfirm = { name, groupId, orderedCategoryIds ->
                viewModel.updateStore(editingStore.id, name, groupId, orderedCategoryIds)
                editingStoreId = null
            }
        )
    }

    if (showAddGroupDialog) {
        GroupDialog(
            title = stringResource(R.string.stores_add_group),
            confirmText = stringResource(R.string.common_add),
            initialName = "",
            onDismiss = { showAddGroupDialog = false },
            onConfirm = { name ->
                viewModel.createGroup(name)
                showAddGroupDialog = false
            }
        )
    }

    val editingGroup = uiState.storeGroups.firstOrNull { it.id == editingGroupId }
    if (editingGroup != null) {
        GroupDialog(
            title = stringResource(R.string.stores_rename_group),
            confirmText = stringResource(R.string.common_save),
            initialName = editingGroup.name,
            onDismiss = { editingGroupId = null },
            onConfirm = { name ->
                viewModel.updateGroup(editingGroup.id, name)
                editingGroupId = null
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.stores_add_store))
            }
        },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading -> {
                    ContainedLoadingIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.stores.isEmpty() && uiState.storeGroups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isFiltering) {
                                "Nothing matches “${uiState.searchQuery}”"
                            } else {
                                "No stores yet. Tap + to add one."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    StoresList(
                        storeGroups = uiState.storeGroups,
                        stores = uiState.stores,
                        isFiltering = isFiltering,
                        onEditStore = { editingStoreId = it.id },
                        onDeleteStore = { viewModel.onDeleteStore(it) },
                        onEditGroup = { editingGroupId = it.id },
                        onDeleteGroup = { viewModel.onDeleteGroup(it) },
                        onAddGroup = { showAddGroupDialog = true },
                        onReorderGroups = { viewModel.onReorderGroups(it) }
                    )
                }
            }
        }
    }
}
