package net.marvinweber.simsli.ui.screens.categories.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

@Composable
fun CategoriesList(
    categories: List<Category>,
    isFiltering: Boolean,
    onEditCategory: (Category) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onReorder: (List<Category>) -> Unit,
    modifier: Modifier = Modifier
) {
    var localCategories by remember(categories) { mutableStateOf(categories) }
    var draggingCategoryId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val lazyListState = rememberLazyListState()

    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        itemsIndexed(
            items = localCategories,
            key = { _, it -> it.id }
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
                CategoryRow(
                    category = category,
                    isDragging = isDragging,
                    onEdit = { onEditCategory(category) },
                    onDelete = { onDeleteCategory(category.id) },
                    showDragHandle = !isFiltering,
                    dragHandleModifier = if (isFiltering) {
                        // Reordering from a filtered view would corrupt sortOrder — disabled while searching
                        Modifier
                    } else {
                        Modifier.pointerInput(category.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingCategoryId = category.id
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y

                                    val currentId = draggingCategoryId ?: return@detectDragGestures
                                    val currentIdx = localCategories.indexOfFirst { it.id == currentId }
                                    if (currentIdx == -1) return@detectDragGestures

                                    val itemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == currentId }
                                        ?: return@detectDragGestures

                                    val currentItemCenter = itemInfo.offset + itemInfo.size / 2 + dragOffsetY

                                    // Check previous item
                                    if (currentIdx > 0) {
                                        val prevCategory = localCategories[currentIdx - 1]
                                        val prevItemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == prevCategory.id }
                                        if (prevItemInfo != null && currentItemCenter < (prevItemInfo.offset + prevItemInfo.size / 2)) {
                                            val targetIdx = currentIdx - 1
                                            val updated = localCategories.toMutableList()
                                            val item = updated.removeAt(currentIdx)
                                            updated.add(targetIdx, item)
                                            localCategories = updated
                                            dragOffsetY += (itemInfo.offset - prevItemInfo.offset)
                                            return@detectDragGestures
                                        }
                                    }

                                    // Check next item
                                    if (currentIdx < localCategories.size - 1) {
                                        val nextCategory = localCategories[currentIdx + 1]
                                        val nextItemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == nextCategory.id }
                                        if (nextItemInfo != null && currentItemCenter > (nextItemInfo.offset + nextItemInfo.size / 2)) {
                                            val targetIdx = currentIdx + 1
                                            val updated = localCategories.toMutableList()
                                            val item = updated.removeAt(currentIdx)
                                            updated.add(targetIdx, item)
                                            localCategories = updated
                                            dragOffsetY -= (nextItemInfo.offset - itemInfo.offset)
                                            return@detectDragGestures
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val movedId = draggingCategoryId
                                    draggingCategoryId = null
                                    dragOffsetY = 0f
                                    if (movedId != null) {
                                        if (categories.map { it.id } != localCategories.map { it.id }) {
                                            onReorder(localCategories)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    draggingCategoryId = null
                                    dragOffsetY = 0f
                                    localCategories = categories
                                }
                            )
                        }
                    }
                )
                if (index < localCategories.lastIndex && !isDragging) {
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

@Composable
fun CategoryRow(
    category: Category,
    isDragging: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    showDragHandle: Boolean = true,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = dragHandleModifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showDragHandle) {
                    Icon(
                        Icons.Default.DragHandle,
                        contentDescription = stringResource(R.string.common_reorder_name, category.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (!category.emoji.isNullOrBlank()) {
                Text(
                    text = category.emoji,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.categories_delete_cd),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
