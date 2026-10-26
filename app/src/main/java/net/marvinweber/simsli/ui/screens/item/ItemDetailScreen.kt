package net.marvinweber.simsli.ui.screens.item

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemLink
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.StoreSelection
import net.marvinweber.simsli.ui.components.EditLinkDialog
import net.marvinweber.simsli.ui.components.LinkUtils
import net.marvinweber.simsli.ui.screens.item.components.ItemDetailsSection
import net.marvinweber.simsli.ui.screens.item.components.ItemNotesSection
import net.marvinweber.simsli.ui.screens.item.components.ItemStoresSection
import net.marvinweber.simsli.ui.screens.item.dialogs.AddLinkDialog
import net.marvinweber.simsli.ui.screens.item.dialogs.CustomUnitDialog
import net.marvinweber.simsli.ui.screens.item.dialogs.DeleteItemDialog
import net.marvinweber.simsli.ui.screens.item.dialogs.DiscardChangesDialog
import net.marvinweber.simsli.ui.screens.item.dialogs.DuplicateItemWarningDialog
import net.marvinweber.simsli.ui.screens.item.dialogs.StoreSelectionDialog
import net.marvinweber.simsli.ui.text

/**
 * Create/edit a catalog item: name, store assignments, type, notes.
 * Entry-level data (quantity, unit, comment) is entered on the list, not here.
 */

/** Form values as they were when the screen opened; compared against to detect pending changes. */
private data class FormBaseline(
    val name: String,
    val notes: String,
    val defaultUnit: String,
    val type: ItemType,
    val storeIds: Set<String>,
    val groupIds: Set<String>,
    val excludedIds: Set<String>,
    val favoriteIds: Set<String>,
    val categoryId: String?,
    /** Link URLs only — titles arrive asynchronously from the web and are not user edits. */
    val linkUrls: Set<String>
) {
    companion object {
        fun empty() = FormBaseline(
            name = "", notes = "", defaultUnit = "", type = ItemType.PERMANENT,
            storeIds = emptySet(), groupIds = emptySet(), excludedIds = emptySet(),
            favoriteIds = emptySet(), categoryId = null, linkUrls = emptySet()
        )
    }
}

private val FormBaselineSaver = listSaver<FormBaseline, Any>(
    save = {
        listOf(
            it.name,
            it.notes,
            it.defaultUnit,
            it.type.name,
            it.storeIds.toList(),
            it.groupIds.toList(),
            it.excludedIds.toList(),
            it.favoriteIds.toList(),
            it.categoryId ?: "",
            it.linkUrls.toList()
        )
    },
    restore = { list ->
        FormBaseline(
            name = list[0] as String,
            notes = list[1] as String,
            defaultUnit = list[2] as String,
            type = ItemType.valueOf(list[3] as String),
            storeIds = (list[4] as List<String>).toSet(),
            groupIds = (list[5] as List<String>).toSet(),
            excludedIds = (list[6] as List<String>).toSet(),
            favoriteIds = (list[7] as List<String>).toSet(),
            categoryId = (list[8] as String).takeIf { it.isNotBlank() },
            linkUrls = (list[9] as List<String>).toSet()
        )
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    onNavigateBack: () -> Unit,
    onNavigateToItemPrices: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ItemDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val events by viewModel.events.collectAsState()

    var itemName by rememberSaveable { mutableStateOf("") }
    var itemNotes by rememberSaveable { mutableStateOf("") }
    var itemDefaultUnit by rememberSaveable { mutableStateOf("") }
    var itemType by rememberSaveable { mutableStateOf<ItemType>(ItemType.PERMANENT) }
    var selectedStoreIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var selectedGroupIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var excludedStoreIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteStoreIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var prefilled by rememberSaveable { mutableStateOf(false) }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var editingLink by remember { mutableStateOf<ItemLink?>(null) }
    var hasManualLinkEdit by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showStoreSelectionDialog by remember { mutableStateOf(false) }
    var showCustomUnitDialog by remember { mutableStateOf(false) }
    var duplicateWarningName by rememberSaveable { mutableStateOf<String?>(null) }
    var duplicateWarningIsSimilar by rememberSaveable { mutableStateOf(false) }
    var pendingAddToList by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current

    // Baseline for pending-change detection: empty for create mode, overwritten
    // by the prefill effect once an existing item is loaded.
    var baseline by rememberSaveable(stateSaver = FormBaselineSaver) { mutableStateOf(FormBaseline.empty()) }

    // Prefill the form once when editing an existing item.
    LaunchedEffect(uiState.existingItem) {
        val item = uiState.existingItem ?: return@LaunchedEffect
        if (prefilled) return@LaunchedEffect
        val notes = item.notes.orEmpty()
        itemName = item.name
        itemNotes = notes
        itemDefaultUnit = item.defaultUnit.orEmpty()
        itemType = item.type
        val groupStoreIds = uiState.stores
            .filter { it.groupId != null && it.groupId in uiState.existingSelection.groupIds }
            .map { it.id }
            .toSet()
        selectedStoreIds = uiState.existingSelection.memberStoreIds - groupStoreIds
        selectedGroupIds = uiState.existingSelection.groupIds
        excludedStoreIds = uiState.existingSelection.excludedStoreIds
        favoriteStoreIds = uiState.existingSelection.favoriteStoreIds
        selectedCategoryId = item.categoryId
        LinkUtils.extractUrls(notes).forEach { url ->
            viewModel.addLink(url)
        }
        baseline = FormBaseline(
            name = item.name,
            notes = notes,
            defaultUnit = item.defaultUnit.orEmpty(),
            type = item.type,
            storeIds = selectedStoreIds,
            groupIds = selectedGroupIds,
            excludedIds = excludedStoreIds,
            favoriteIds = favoriteStoreIds,
            categoryId = item.categoryId,
            linkUrls = (item.links.map { it.url } + LinkUtils.extractUrls(notes)).toSet()
        )
        prefilled = true
    }

    events?.let { event ->
        when (event) {
            is ItemDetailUiEvent.NavigateBack -> {
                onNavigateBack()
                viewModel.onEventConsumed()
            }
            is ItemDetailUiEvent.ShowError -> {
                val message = event.message.text()
                LaunchedEffect(event) {
                    snackbarHostState.showSnackbar(message)
                    viewModel.onEventConsumed()
                }
            }
            is ItemDetailUiEvent.ShowDuplicateWarning -> {
                duplicateWarningName = event.matchedName
                duplicateWarningIsSimilar = event.matchType == net.marvinweber.simsli.domain.model.ItemMatchType.SIMILAR
                viewModel.onEventConsumed()
            }
        }
    }

    // Pending-change detection
    val current = FormBaseline(
        name = itemName.trim(),
        notes = itemNotes.trim(),
        defaultUnit = itemDefaultUnit.trim(),
        type = itemType,
        storeIds = selectedStoreIds,
        groupIds = selectedGroupIds,
        excludedIds = excludedStoreIds,
        favoriteIds = favoriteStoreIds,
        categoryId = selectedCategoryId,
        linkUrls = uiState.links.map { it.url }.toSet()
    )
    val hasPriceEdits = uiState.priceEdits.prices.any { (storeId, minor) ->
        minor != uiState.priceRows.firstOrNull { it.storeId == storeId }?.priceMinor
    }
    val hasReferenceSizeEdits = uiState.priceEdits.referenceSizeEdited &&
        uiState.priceEdits.effectiveReferenceSize(uiState.existingItem?.referenceSize) !=
        uiState.existingItem?.referenceSize
    val hasPendingChanges =
        (baseline != current || hasPriceEdits || hasReferenceSizeEdits || hasManualLinkEdit) && !uiState.isSaving

    val requestBack = {
        if (hasPendingChanges) showDiscardDialog = true else viewModel.onBack()
    }
    BackHandler(enabled = hasPendingChanges) {
        showDiscardDialog = true
    }

    val saveForm: (Boolean, Boolean) -> Unit = { force, addToList ->
        LinkUtils.extractUrls(itemNotes).forEach { url ->
            viewModel.addLink(url)
        }
        val groupStoreIds = uiState.stores
            .filter { it.groupId != null && it.groupId in selectedGroupIds }
            .map { it.id }
            .toSet()
        viewModel.saveItem(
            name = itemName,
            notes = itemNotes,
            type = itemType,
            selection = StoreSelection(
                memberStoreIds = selectedStoreIds - groupStoreIds,
                excludedStoreIds = excludedStoreIds,
                groupIds = selectedGroupIds,
                favoriteStoreIds = favoriteStoreIds
            ),
            selectedCategoryId = selectedCategoryId,
            defaultUnit = itemDefaultUnit,
            force = force,
            addToList = addToList
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(if (uiState.existingItem == null) R.string.add_item else R.string.item_edit)) },
                navigationIcon = {
                    IconButton(onClick = requestBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            pendingAddToList = false
                            saveForm(false, false)
                        },
                        enabled = itemName.isNotBlank() && !uiState.isSaving && !uiState.isWaitingForItem
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = stringResource(R.string.common_save)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.existingItem == null) {
                    FilledTonalButton(
                        onClick = {
                            pendingAddToList = false
                            saveForm(false, false)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        enabled = itemName.isNotBlank() && !uiState.isSaving
                    ) {
                        Text(
                            text = stringResource(R.string.common_add),
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            pendingAddToList = true
                            saveForm(false, true)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        enabled = itemName.isNotBlank() && !uiState.isSaving
                    ) {
                        Text(
                            text = stringResource(R.string.item_add_to_catalog_and_list),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Button(
                        onClick = { saveForm(false, false) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        enabled = itemName.isNotBlank() && !uiState.isSaving
                    ) {
                        Text(
                            text = stringResource(R.string.common_save),
                            textAlign = TextAlign.Center
                        )
                    }

                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        enabled = !uiState.isSaving
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.item_delete_button),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        modifier = modifier.imePadding()
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxWidth()
        ) {
            when {
                uiState.isLoading || uiState.isWaitingForItem -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = {
                                    focusManager.clearFocus()
                                })
                            }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Item name
                        OutlinedTextField(
                            value = itemName,
                            onValueChange = { itemName = it },
                            label = { Text(stringResource(R.string.item_name_placeholder)) },
                            placeholder = { Text(stringResource(R.string.item_name_placeholder)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Category + Default Unit + One-time banner
                        ItemDetailsSection(
                            categories = uiState.categories,
                            selectedCategoryId = selectedCategoryId,
                            onSelectCategory = { selectedCategoryId = it },
                            itemDefaultUnit = itemDefaultUnit,
                            onSelectUnit = { itemDefaultUnit = it },
                            onOpenCustomUnitDialog = { showCustomUnitDialog = true },
                            isExistingItem = uiState.existingItem != null,
                            itemType = itemType,
                            onPromoteToPermanent = { itemType = ItemType.PERMANENT }
                        )

                        // Stores
                        ItemStoresSection(
                            stores = uiState.stores,
                            storeGroups = uiState.storeGroups,
                            selectedStoreIds = selectedStoreIds,
                            selectedGroupIds = selectedGroupIds,
                            excludedStoreIds = excludedStoreIds,
                            favoriteStoreIds = favoriteStoreIds,
                            onOpenStoreSelection = { showStoreSelectionDialog = true }
                        )

                        // Store prices (STORE-6)
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToItemPrices() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.prices_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                uiState.priceEdits
                                    .effectiveReferenceSize(uiState.existingItem?.referenceSize)
                                    ?.let { refSize ->
                                        Text(
                                            text = refSize,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Notes & links
                        ItemNotesSection(
                            notes = itemNotes,
                            onNotesChange = { newText ->
                                itemNotes = newText
                            },
                            onLinkDetected = { url ->
                                viewModel.addLink(url)
                            },
                            links = uiState.links,
                            onEditLink = { link ->
                                editingLink = link
                            },
                            onOpenAddLinkDialog = { showAddLinkDialog = true }
                        )
                    }
                }
            }
        }
    }

    editingLink?.let { link ->
        EditLinkDialog(
            initialUrl = link.url,
            initialTitle = link.title,
            onConfirm = { newUrl, newTitle ->
                hasManualLinkEdit = true
                val oldUrl = link.url
                if (itemNotes.contains(oldUrl, ignoreCase = true)) {
                    itemNotes = itemNotes.replace(oldUrl, newUrl, ignoreCase = true)
                } else {
                    val withoutScheme = oldUrl.removePrefix("https://").removePrefix("http://")
                    if (itemNotes.contains(withoutScheme, ignoreCase = true)) {
                        itemNotes = itemNotes.replace(withoutScheme, newUrl, ignoreCase = true)
                    }
                }
                viewModel.updateLink(link.url, newUrl, newTitle)
                editingLink = null
            },
            onDelete = {
                hasManualLinkEdit = true
                val oldUrl = link.url
                if (itemNotes.contains(oldUrl, ignoreCase = true)) {
                    itemNotes = itemNotes.replace(oldUrl, "").trim()
                } else {
                    val withoutScheme = oldUrl.removePrefix("https://").removePrefix("http://")
                    if (itemNotes.contains(withoutScheme, ignoreCase = true)) {
                        itemNotes = itemNotes.replace(withoutScheme, "").trim()
                    }
                }
                viewModel.removeLink(link.url)
                editingLink = null
            },
            onDismiss = { editingLink = null }
        )
    }

    if (showAddLinkDialog) {
        AddLinkDialog(
            onConfirm = { url ->
                viewModel.addLink(url)
                showAddLinkDialog = false
            },
            onDismiss = { showAddLinkDialog = false }
        )
    }

    if (showCustomUnitDialog) {
        CustomUnitDialog(
            initialValue = itemDefaultUnit,
            onConfirm = { unit ->
                itemDefaultUnit = unit
                showCustomUnitDialog = false
            },
            onDismiss = { showCustomUnitDialog = false }
        )
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onDiscard = {
                showDiscardDialog = false
                viewModel.onBack()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }

    if (showDeleteDialog) {
        DeleteItemDialog(
            itemName = itemName,
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteItem()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showStoreSelectionDialog) {
        StoreSelectionDialog(
            groups = uiState.storeGroups,
            stores = uiState.stores,
            selectedGroupIds = selectedGroupIds,
            selectedStoreIds = selectedStoreIds,
            excludedStoreIds = excludedStoreIds,
            favoriteStoreIds = favoriteStoreIds,
            onToggleGroup = { groupId ->
                selectedGroupIds = if (groupId in selectedGroupIds) {
                    selectedGroupIds - groupId
                } else {
                    selectedGroupIds + groupId
                }
            },
            onToggleStore = { storeId ->
                selectedStoreIds = if (storeId in selectedStoreIds) {
                    selectedStoreIds - storeId
                } else {
                    selectedStoreIds + storeId
                }
            },
            onToggleExclusion = { storeId ->
                excludedStoreIds = if (storeId in excludedStoreIds) {
                    excludedStoreIds - storeId
                } else {
                    excludedStoreIds + storeId
                }
            },
            onToggleFavorite = { storeId ->
                favoriteStoreIds = if (storeId in favoriteStoreIds) {
                    favoriteStoreIds - storeId
                } else {
                    favoriteStoreIds + storeId
                }
            },
            onDismiss = { showStoreSelectionDialog = false }
        )
    }

    duplicateWarningName?.let { name ->
        DuplicateItemWarningDialog(
            matchedName = name,
            isSimilar = duplicateWarningIsSimilar,
            isEditing = uiState.existingItem != null,
            onConfirm = {
                val addToList = pendingAddToList
                duplicateWarningName = null
                duplicateWarningIsSimilar = false
                saveForm(true, addToList)
            },
            onDismiss = {
                duplicateWarningName = null
                duplicateWarningIsSimilar = false
                pendingAddToList = false
            }
        )
    }
}
