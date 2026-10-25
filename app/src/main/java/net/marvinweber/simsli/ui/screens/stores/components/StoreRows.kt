package net.marvinweber.simsli.ui.screens.stores.components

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreGroup

@Composable
fun StoresList(
    storeGroups: List<StoreGroup>,
    stores: List<Store>,
    isFiltering: Boolean,
    onEditStore: (Store) -> Unit,
    onDeleteStore: (String) -> Unit,
    onEditGroup: (StoreGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onAddGroup: () -> Unit,
    onReorderGroups: (List<StoreGroup>) -> Unit
) {
    var localGroups by remember(storeGroups) { mutableStateOf(storeGroups) }
    var draggingGroupId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val lazyListState = rememberLazyListState()

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        localGroups.forEachIndexed { _, group ->
            val isDragging = group.id == draggingGroupId
            item(key = "group:${group.id}") {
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
                    GroupRow(
                        group = group,
                        isDragging = isDragging,
                        storeCount = stores.count { it.groupId == group.id },
                        onEdit = { onEditGroup(group) },
                        onDelete = { onDeleteGroup(group.id) },
                        showDragHandle = !isFiltering,
                        dragHandleModifier = if (isFiltering) {
                            // Reordering from a filtered view would corrupt sortOrder — disabled while searching
                            Modifier
                        } else {
                            Modifier.pointerInput(group.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingGroupId = group.id
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y

                                        val currentId = draggingGroupId ?: return@detectDragGestures
                                        val currentIdx = localGroups.indexOfFirst { it.id == currentId }
                                        if (currentIdx == -1) return@detectDragGestures

                                        val itemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.key == "group:$currentId" }
                                            ?: return@detectDragGestures

                                        val currentItemCenter = itemInfo.offset + itemInfo.size / 2 + dragOffsetY

                                        // Check previous group
                                        if (currentIdx > 0) {
                                            val prevGroup = localGroups[currentIdx - 1]
                                            val prevItemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                                .firstOrNull { it.key == "group:${prevGroup.id}" }
                                            if (prevItemInfo != null && currentItemCenter < (prevItemInfo.offset + prevItemInfo.size / 2)) {
                                                val targetIdx = currentIdx - 1
                                                val updated = localGroups.toMutableList()
                                                val item = updated.removeAt(currentIdx)
                                                updated.add(targetIdx, item)
                                                localGroups = updated
                                                dragOffsetY += (itemInfo.offset - prevItemInfo.offset)
                                                return@detectDragGestures
                                            }
                                        }

                                        // Check next group
                                        if (currentIdx < localGroups.size - 1) {
                                            val nextGroup = localGroups[currentIdx + 1]
                                            val nextItemInfo = lazyListState.layoutInfo.visibleItemsInfo
                                                .firstOrNull { it.key == "group:${nextGroup.id}" }
                                            if (nextItemInfo != null && currentItemCenter > (nextItemInfo.offset + nextItemInfo.size / 2)) {
                                                val targetIdx = currentIdx + 1
                                                val updated = localGroups.toMutableList()
                                                val item = updated.removeAt(currentIdx)
                                                updated.add(targetIdx, item)
                                                localGroups = updated
                                                dragOffsetY -= (nextItemInfo.offset - itemInfo.offset)
                                                return@detectDragGestures
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        val movedId = draggingGroupId
                                        draggingGroupId = null
                                        dragOffsetY = 0f
                                        if (movedId != null) {
                                            if (storeGroups.map { it.id } != localGroups.map { it.id }) {
                                                onReorderGroups(localGroups)
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        draggingGroupId = null
                                        dragOffsetY = 0f
                                        localGroups = storeGroups
                                    }
                                )
                            }
                        }
                    )
                }
            }

            itemsIndexed(
                items = stores.filter { it.groupId == group.id },
                key = { _, store -> store.id }
            ) { storeIndex, store ->
                Column(modifier = Modifier.animateItem()) {
                    StoreRow(
                        store = store,
                        indented = true,
                        onClick = { onEditStore(store) },
                        onDelete = { onDeleteStore(store.id) }
                    )
                    val groupStores = stores.filter { it.groupId == group.id }
                    if (storeIndex < groupStores.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }

        if (localGroups.isNotEmpty() || stores.any { it.groupId == null }) {
            item(key = "add_group") {
                TextButton(onClick = onAddGroup) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.stores_add_group))
                }
            }
        }

        val ungroupedStores = stores.filter { it.groupId == null }
        itemsIndexed(
            items = ungroupedStores,
            key = { _, store -> "ungrouped:${store.id}" }
        ) { storeIndex, store ->
            Column(modifier = Modifier.animateItem()) {
                if (storeIndex == 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )
                }
                StoreRow(
                    store = store,
                    indented = false,
                    onClick = { onEditStore(store) },
                    onDelete = { onDeleteStore(store.id) }
                )
                if (storeIndex < ungroupedStores.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )
                }
            }
        }
    }
}

@Composable
fun GroupRow(
    group: StoreGroup,
    isDragging: Boolean,
    storeCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    showDragHandle: Boolean = true,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer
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
                        contentDescription = stringResource(R.string.common_reorder_name, group.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = group.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "$storeCount",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.stores_delete_group_cd),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun StoreRow(
    store: Store,
    indented: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = if (indented) 56.dp else 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .padding(end = 0.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = store.name,
                style = MaterialTheme.typography.bodyLarge,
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
                    contentDescription = stringResource(R.string.stores_delete_store_cd),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
