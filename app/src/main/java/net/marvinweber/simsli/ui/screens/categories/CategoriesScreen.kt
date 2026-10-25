package net.marvinweber.simsli.ui.screens.categories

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.screens.categories.components.CategoriesList
import net.marvinweber.simsli.ui.screens.categories.dialogs.CategoryDialog
import net.marvinweber.simsli.ui.screens.categories.dialogs.DeleteCategoryDialog

/**
 * The Categories sub-tab of the Catalog tab (CAT-3).
 * Supports creating, editing (name + emoji), deleting (with uncategorize warning),
 * and drag-to-reorder global category order.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CategoriesTabContent(
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val events by viewModel.events.collectAsState()
    // Re-sync the ViewModel whenever this sub-tab enters composition so a restored
    // query (e.g. after switching bottom tabs) filters again.
    LaunchedEffect(searchQuery) { viewModel.setSearchQuery(searchQuery) }
    val isFiltering = uiState.searchQuery.isNotBlank()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by rememberSaveable { mutableStateOf<Triple<String, String, String?>?>(null) }

    events?.let { event ->
        when (event) {
            is CategoriesUiEvent.ShowError -> {
                // Handled via snackbar in future revisions
                viewModel.onEventConsumed()
            }
            is CategoriesUiEvent.ConfirmDeleteCategory -> {
                pendingDelete = Triple(event.categoryId, event.categoryName, event.categoryEmoji)
                viewModel.onEventConsumed()
            }
        }
    }

    if (showAddDialog) {
        CategoryDialog(
            title = stringResource(R.string.categories_add),
            confirmText = stringResource(R.string.common_add),
            onDismiss = { showAddDialog = false },
            onConfirm = { name, emoji ->
                viewModel.createCategory(name, emoji)
                showAddDialog = false
            }
        )
    }

    val editingCategory = uiState.categories.firstOrNull { it.id == editingCategoryId }
    if (editingCategory != null) {
        CategoryDialog(
            title = stringResource(R.string.categories_edit),
            confirmText = stringResource(R.string.common_save),
            initialName = editingCategory.name,
            initialEmoji = editingCategory.emoji,
            onDismiss = { editingCategoryId = null },
            onConfirm = { name, emoji ->
                viewModel.updateCategory(editingCategory.id, name, emoji)
                editingCategoryId = null
            }
        )
    }

    pendingDelete?.let { (id, name, emoji) ->
        DeleteCategoryDialog(
            categoryName = name,
            categoryEmoji = emoji,
            onConfirm = {
                viewModel.confirmDeleteCategory(id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.categories_add))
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
                uiState.categories.isEmpty() -> {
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
                                "No categories yet. Tap + to add one."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    CategoriesList(
                        categories = uiState.categories,
                        isFiltering = isFiltering,
                        onEditCategory = { editingCategoryId = it.id },
                        onDeleteCategory = { viewModel.onDeleteCategory(it) },
                        onReorder = { viewModel.onReorder(it) }
                    )
                }
            }
        }
    }
}
