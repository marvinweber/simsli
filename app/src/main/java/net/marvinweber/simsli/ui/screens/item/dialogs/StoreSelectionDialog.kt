package net.marvinweber.simsli.ui.screens.item.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreGroup

/**
 * Checkbox tree for the item's store selection (STORE-7): groups by sortOrder
 * with nested member stores, ungrouped stores as plain rows. Checking a group
 * selects it and switches its members to exclude toggles (⊘, struck-through
 * when excluded, tap to re-include); with the group unchecked, members are
 * normal include checkboxes.
 */
@Composable
fun StoreSelectionDialog(
    groups: List<StoreGroup>,
    stores: List<Store>,
    selectedGroupIds: Set<String>,
    selectedStoreIds: Set<String>,
    excludedStoreIds: Set<String>,
    favoriteStoreIds: Set<String>,
    onToggleGroup: (String) -> Unit,
    onToggleStore: (String) -> Unit,
    onToggleExclusion: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showHelpDialog by remember { mutableStateOf(false) }
    var pendingGroupNudge by remember { mutableStateOf<StoreGroup?>(null) }

    val handleToggleStore: (Store) -> Unit = { store ->
        val adding = store.id !in selectedStoreIds
        onToggleStore(store.id)
        val groupId = store.groupId
        if (adding && groupId != null && groupId !in selectedGroupIds) {
            val groupMembers = stores.filter { it.groupId == groupId }
            if (groupMembers.isNotEmpty() && groupMembers.all { it.id == store.id || it.id in selectedStoreIds }) {
                pendingGroupNudge = groups.find { it.id == groupId }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
        },
        title = { Text(stringResource(R.string.item_select_stores)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                Surface(
                    onClick = { showHelpDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.item_select_stores_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    groups.forEach { group ->
                        val groupSelected = group.id in selectedGroupIds
                        val members = stores.filter { it.groupId == group.id }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleGroup(group.id) }
                        ) {
                            Checkbox(
                                checked = groupSelected,
                                onCheckedChange = { onToggleGroup(group.id) }
                            )
                            Icon(
                                imageVector = Icons.Outlined.Category,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        members.forEach { member ->
                            val excluded = member.id in excludedStoreIds
                            if (groupSelected) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleExclusion(member.id) }
                                        .padding(start = 32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = member.name,
                                        textDecoration = TextDecoration.LineThrough.takeIf { excluded },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = if (excluded) 0.6f else 1f
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!excluded) {
                                        val isFavorite = member.id in favoriteStoreIds
                                        IconButton(
                                            onClick = { onToggleFavorite(member.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = stringResource(if (isFavorite) R.string.item_remove_favorite else R.string.item_add_favorite, member.name),
                                                tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onToggleExclusion(member.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Block,
                                            contentDescription = stringResource(if (excluded) R.string.item_reinclude else R.string.item_exclude, member.name),
                                            tint = if (excluded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { handleToggleStore(member) }
                                        .padding(start = 32.dp)
                                ) {
                                    Checkbox(
                                        checked = member.id in selectedStoreIds,
                                        onCheckedChange = { handleToggleStore(member) }
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(member.name, modifier = Modifier.weight(1f))
                                    if (member.id in selectedStoreIds) {
                                        val isFavorite = member.id in favoriteStoreIds
                                        IconButton(
                                            onClick = { onToggleFavorite(member.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = stringResource(if (isFavorite) R.string.item_remove_favorite else R.string.item_add_favorite, member.name),
                                                tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val ungroupedStores = stores.filter { it.groupId == null }
                    if (groups.isNotEmpty() && ungroupedStores.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                    ungroupedStores.forEach { store ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleStore(store.id) }
                        ) {
                            Checkbox(
                                checked = store.id in selectedStoreIds,
                                onCheckedChange = { onToggleStore(store.id) }
                            )
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(store.name, modifier = Modifier.weight(1f))
                            if (store.id in selectedStoreIds) {
                                val isFavorite = store.id in favoriteStoreIds
                                IconButton(
                                    onClick = { onToggleFavorite(store.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = stringResource(if (isFavorite) R.string.item_remove_favorite else R.string.item_add_favorite, store.name),
                                        tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )

    if (showHelpDialog) {
        StoreSelectionHelpDialog(onDismiss = { showHelpDialog = false })
    }

    pendingGroupNudge?.let { nudgeGroup ->
        AlertDialog(
            onDismissRequest = { pendingGroupNudge = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(stringResource(R.string.item_select_group_nudge_title, nudgeGroup.name))
            },
            text = {
                Text(stringResource(R.string.item_select_group_nudge_body, nudgeGroup.name))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleGroup(nudgeGroup.id)
                        pendingGroupNudge = null
                    }
                ) {
                    Text(stringResource(R.string.item_select_group_nudge_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingGroupNudge = null }) {
                    Text(stringResource(R.string.item_select_group_nudge_dismiss))
                }
            }
        )
    }
}

@Composable
fun StoreSelectionHelpDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.item_select_stores_help_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.item_select_stores_help_groups_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.item_select_stores_help_groups_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFB300),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.item_select_stores_help_favorites_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.item_select_stores_help_favorites_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.item_select_stores_help_exclude_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.item_select_stores_help_exclude_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_got_it))
            }
        }
    )
}
