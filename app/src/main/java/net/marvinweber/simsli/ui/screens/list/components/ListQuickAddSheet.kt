package net.marvinweber.simsli.ui.screens.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.util.SearchFold
import net.marvinweber.simsli.ui.components.EntryFormFields
import net.marvinweber.simsli.ui.screens.list.AddSelection
import net.marvinweber.simsli.ui.screens.list.CatalogItemUi
import net.marvinweber.simsli.ui.screens.list.ListUiState

private const val MAX_SUGGESTIONS = 5

/**
 * Quick-add flow (LIST-2): search state with up to [MAX_SUGGESTIONS] catalog
 * suggestions plus a NEW "‹query›" row, moving into a compact entry-details
 * form upon selection. The entry editor is surfaced directly for hits that
 * already have an entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemsSheet(
    uiState: ListUiState,
    onQueryChange: (String) -> Unit,
    onSuggestionClick: (CatalogItemUi) -> Unit,
    onSelectNew: () -> Unit,
    onBackToSearch: () -> Unit,
    onAdd: (
        saveToCatalog: Boolean,
        quantity: String,
        unit: String,
        comment: String,
        closeAfter: Boolean
    ) -> Unit,
    onAddAndEdit: (
        quantity: String,
        unit: String,
        comment: String
    ) -> Unit,
    onOpenItemDetails: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        val selection = uiState.addSelection
        if (selection == null) {
            AddItemsSearchContent(
                uiState = uiState,
                onQueryChange = onQueryChange,
                onSuggestionClick = onSuggestionClick,
                onSelectNew = onSelectNew
            )
        } else {
            AddItemsSelectedContent(
                selection = selection,
                isAddInProgress = uiState.isAddInProgress,
                onBackToSearch = onBackToSearch,
                onAdd = onAdd,
                onAddAndEdit = onAddAndEdit,
                onOpenItemDetails = onOpenItemDetails
            )
        }
    }
}

@Composable
private fun AddItemsSearchContent(
    uiState: ListUiState,
    onQueryChange: (String) -> Unit,
    onSuggestionClick: (CatalogItemUi) -> Unit,
    onSelectNew: () -> Unit
) {
    var queryText by remember { mutableStateOf(uiState.addQuery) }
    val query = queryText.trim()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item(key = "search") {
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it; onQueryChange(it) },
                label = { Text(stringResource(R.string.list_search_or_add)) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        if (query.isNotEmpty()) {
            item(key = "create_new") {
                ListItem(
                    onClick = {
                        keyboard?.hide()
                        onSelectNew()
                    },
                    leadingContent = { NewItemBadge() },
                    supportingContent = { Text(stringResource(R.string.list_new_not_in_catalog)) }
                ) {
                    Text("\"$query\"")
                }
            }

            val foldedQuery = SearchFold.fold(query)
            val suggestions = uiState.catalog
                .filter { SearchFold.fold(it.item.name).contains(foldedQuery) }
                .sortedWith(
                    compareBy(
                        { !SearchFold.fold(it.item.name).startsWith(foldedQuery) },
                        { it.item.name.lowercase() }
                    )
                )
                .take(MAX_SUGGESTIONS)

            items(suggestions, key = { it.item.id }) { catalogItem ->
                ListItem(
                    onClick = {
                        keyboard?.hide()
                        onSuggestionClick(catalogItem)
                    },
                    trailingContent = {
                        if (catalogItem.isOnActiveList) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.list_on_list),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                ) {
                    Text(
                        text = catalogItem.item.name,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AddItemsSelectedContent(
    selection: AddSelection,
    isAddInProgress: Boolean,
    onBackToSearch: () -> Unit,
    onAdd: (
        saveToCatalog: Boolean,
        quantity: String,
        unit: String,
        comment: String,
        closeAfter: Boolean
    ) -> Unit,
    onAddAndEdit: (
        quantity: String,
        unit: String,
        comment: String
    ) -> Unit,
    onOpenItemDetails: (() -> Unit)? = null
) {
    var quantityText by remember(selection) { mutableStateOf("") }
    var unitText by remember(selection) {
        mutableStateOf((selection as? AddSelection.Existing)?.item?.defaultUnit.orEmpty())
    }
    var commentText by remember(selection) { mutableStateOf("") }
    var saveToCatalog by remember(selection) { mutableStateOf(false) }
    var showTypeHelp by remember(selection) { mutableStateOf(false) }

    val name = when (selection) {
        is AddSelection.Existing -> selection.item.name
        is AddSelection.New -> selection.name
    }
    val existingItem = (selection as? AddSelection.Existing)?.item

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ListItem(
            onClick = onBackToSearch,
            leadingContent = if (selection is AddSelection.New) {
                { NewItemBadge() }
            } else {
                null
            },
            supportingContent = if (selection is AddSelection.New) {
                { Text(stringResource(R.string.list_new_not_in_catalog)) }
            } else {
                null
            },
            trailingContent = {
                IconButton(onClick = onBackToSearch) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.list_back_to_search))
                }
            }
        ) {
            Row(
                modifier = if (onOpenItemDetails != null) {
                    Modifier.clickable(onClick = onOpenItemDetails)
                } else {
                    Modifier
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onOpenItemDetails != null) {
                        Modifier.weight(1f, fill = false)
                    } else {
                        Modifier
                    }
                )
                if (onOpenItemDetails != null) {
                    Box(modifier = Modifier.padding(8.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.common_edit_item_details),
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        EntryFormFields(
            quantityText = quantityText,
            onQuantityChange = { quantityText = it },
            unitText = unitText,
            onUnitChange = { unitText = it },
            commentText = commentText,
            onCommentChange = { commentText = it },
            note = existingItem?.notes,
            links = existingItem?.links ?: emptyList()
        )

        if (selection is AddSelection.New) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = saveToCatalog,
                    onCheckedChange = { saveToCatalog = it }
                )
                Text(
                    text = stringResource(R.string.list_save_to_catalog, name),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showTypeHelp = !showTypeHelp }) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.list_explain_option)
                    )
                }
            }
            AnimatedVisibility(visible = showTypeHelp) {
                Text(
                    text = if (saveToCatalog) {
                        stringResource(R.string.list_help_permanent)
                    } else {
                        stringResource(R.string.list_help_one_time)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = saveToCatalog) {
                OutlinedButton(
                    onClick = { onAddAndEdit(quantityText, unitText, commentText) },
                    enabled = !isAddInProgress,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.list_add_and_edit))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = { onAdd(saveToCatalog, quantityText, unitText, commentText, false) },
                enabled = !isAddInProgress,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.common_add))
            }
            Button(
                onClick = { onAdd(saveToCatalog, quantityText, unitText, commentText, true) },
                enabled = !isAddInProgress,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.list_add_and_close))
            }
        }
    }
}

@Composable
fun NewItemBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .padding(6.dp)
                .size(18.dp)
        )
    }
}
