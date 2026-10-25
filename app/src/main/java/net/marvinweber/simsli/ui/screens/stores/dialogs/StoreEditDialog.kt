package net.marvinweber.simsli.ui.screens.stores.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreGroup

@Composable
fun StoreEditDialog(
    store: Store,
    groupOptions: List<StoreGroup>,
    householdCategories: List<Category>,
    initialStoreCategoryIds: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, List<String>) -> Unit
) {
    var name by rememberSaveable(store.id) { mutableStateOf(store.name) }
    var selectedGroupId by rememberSaveable(store.id) { mutableStateOf(store.groupId) }
    var groupMenuExpanded by remember { mutableStateOf(false) }

    // Checked category IDs in explicit aisle order (STORE-4)
    var checkedCategoryIds by remember(store.id, initialStoreCategoryIds) {
        mutableStateOf(initialStoreCategoryIds)
    }

    var draggingCategoryId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val lazyListState = rememberLazyListState()

    val categoryById = remember(householdCategories) { householdCategories.associateBy { it.id } }
    val checkedCategories = checkedCategoryIds.mapNotNull { categoryById[it] }
    val uncheckedCategories = householdCategories.filter { it.id !in checkedCategoryIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stores_edit_store)) },
        text = {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                item(key = "field:name") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.stores_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item(key = "field:group") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.stores_group_label),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box {
                        FilterChip(
                            selected = true,
                            onClick = { groupMenuExpanded = true },
                            label = {
                                Text(
                                    selectedGroupId?.let { id ->
                                        groupOptions.firstOrNull { it.id == id }?.name
                                    } ?: stringResource(R.string.stores_no_group),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = groupMenuExpanded,
                            onDismissRequest = { groupMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.stores_no_group)) },
                                onClick = {
                                    selectedGroupId = null
                                    groupMenuExpanded = false
                                }
                            )
                            groupOptions.forEach { group ->
                                DropdownMenuItem(
                                    text = { Text(group.name) },
                                    onClick = {
                                        selectedGroupId = group.id
                                        groupMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.stores_aisle_order),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.stores_aisle_order_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (householdCategories.isEmpty()) {
                    item(key = "empty:categories") {
                        Text(
                            text = stringResource(R.string.stores_no_categories_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    if (checkedCategories.isEmpty()) {
                        item(key = "empty:checked") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.stores_all_default_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = checkedCategories,
                            key = { _, cat -> "checked:${cat.id}" }
                        ) { index, category ->
                            val isDragging = category.id == draggingCategoryId
                            Column(
                                modifier = if (isDragging) {
                                    Modifier
                                        .zIndex(1f)
                                        .graphicsLayer { translationY = dragOffsetY }
                                        .shadow(8.dp, shape = MaterialTheme.shapes.small)
                                } else {
                                    Modifier
                                        .zIndex(0f)
                                        .animateItem()
                                }
                            ) {
                                CheckedCategoryRow(
                                    category = category,
                                    index = index,
                                    isDragging = isDragging,
                                    onUncheck = {
                                        checkedCategoryIds = checkedCategoryIds - category.id
                                    },
                                    dragHandleModifier = Modifier.pointerInput(category.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingCategoryId = category.id
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y

                                                val currentId = draggingCategoryId ?: return@detectDragGestures
                                                val currentIdx = checkedCategoryIds.indexOf(currentId)
                                                if (currentIdx == -1) return@detectDragGestures

                                                val itemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                                    .firstOrNull { it.key == "checked:$currentId" }
                                                    ?: return@detectDragGestures

                                                val currentItemCenter = itemInfo.offset + itemInfo.size / 2 + dragOffsetY

                                                // Check previous item
                                                if (currentIdx > 0) {
                                                    val prevId = checkedCategoryIds[currentIdx - 1]
                                                    val prevItemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                                        .firstOrNull { it.key == "checked:$prevId" }
                                                    if (prevItemInfo != null && currentItemCenter < (prevItemInfo.offset + prevItemInfo.size / 2)) {
                                                        val targetIdx = currentIdx - 1
                                                        val updated = checkedCategoryIds.toMutableList()
                                                        val item = updated.removeAt(currentIdx)
                                                        updated.add(targetIdx, item)
                                                        checkedCategoryIds = updated
                                                        dragOffsetY += (itemInfo.offset - prevItemInfo.offset)
                                                        return@detectDragGestures
                                                    }
                                                }

                                                // Check next item
                                                if (currentIdx < checkedCategoryIds.size - 1) {
                                                    val nextId = checkedCategoryIds[currentIdx + 1]
                                                    val nextItemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                                        .firstOrNull { it.key == "checked:$nextId" }
                                                    if (nextItemInfo != null && currentItemCenter > (nextItemInfo.offset + nextItemInfo.size / 2)) {
                                                        val targetIdx = currentIdx + 1
                                                        val updated = checkedCategoryIds.toMutableList()
                                                        val item = updated.removeAt(currentIdx)
                                                        updated.add(targetIdx, item)
                                                        checkedCategoryIds = updated
                                                        dragOffsetY -= (nextItemInfo.offset - itemInfo.offset)
                                                        return@detectDragGestures
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                draggingCategoryId = null
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingCategoryId = null
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (uncheckedCategories.isNotEmpty()) {
                        item(key = "header:unchecked") {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (checkedCategories.isEmpty()) stringResource(R.string.stores_section_categories) else stringResource(R.string.stores_section_other_categories),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        items(
                            items = uncheckedCategories,
                            key = { "unchecked:${it.id}" }
                        ) { category ->
                            UncheckedCategoryRow(
                                category = category,
                                onCheck = {
                                    checkedCategoryIds = checkedCategoryIds + category.id
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedGroupId, checkedCategoryIds) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun CheckedCategoryRow(
    category: Category,
    index: Int,
    isDragging: Boolean,
    onUncheck: () -> Unit,
    dragHandleModifier: Modifier = Modifier
) {
    Surface(
        color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUncheck() }
                .padding(vertical = 4.dp, horizontal = 2.dp)
        ) {
            Checkbox(
                checked = true,
                onCheckedChange = { onUncheck() }
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (category.emoji != null) {
                Text(text = category.emoji, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = stringResource(R.string.common_reorder_name, category.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = dragHandleModifier.padding(8.dp)
            )
        }
    }
}

@Composable
fun UncheckedCategoryRow(
    category: Category,
    onCheck: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheck() }
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Checkbox(
            checked = false,
            onCheckedChange = { onCheck() }
        )
        Spacer(modifier = Modifier.width(4.dp))
        if (category.emoji != null) {
            Text(text = category.emoji, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = category.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
