package net.marvinweber.simsli.ui.screens.item.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreGroup

@Composable
fun ItemStoresSection(
    stores: List<Store>,
    storeGroups: List<StoreGroup>,
    selectedStoreIds: Set<String>,
    selectedGroupIds: Set<String>,
    excludedStoreIds: Set<String>,
    favoriteStoreIds: Set<String>,
    onOpenStoreSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    DetailCard(
        title = stringResource(R.string.stores),
        action = {
            TextButton(
                onClick = onOpenStoreSelection,
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.common_edit), style = MaterialTheme.typography.labelMedium)
            }
        },
        modifier = modifier
    ) {
        val explicitStores = stores.filter { it.id in selectedStoreIds && it.groupId !in selectedGroupIds }
        val selectedGroups = storeGroups.filter { it.id in selectedGroupIds }

        if (stores.isEmpty() && storeGroups.isEmpty()) {
            Text(
                text = stringResource(R.string.item_no_stores_created),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (selectedGroups.isEmpty() && explicitStores.isEmpty()) {
            Text(
                text = stringResource(R.string.item_no_stores_assigned),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                selectedGroups.forEach { group ->
                    val excludedStores = stores
                        .filter { it.groupId == group.id && it.id in excludedStoreIds }
                    val groupFavorites = stores
                        .filter { it.groupId == group.id && it.id !in excludedStoreIds && it.id in favoriteStoreIds }
                    InputChip(
                        selected = true,
                        onClick = onOpenStoreSelection,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Category,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        label = {
                            if (excludedStores.isEmpty() && groupFavorites.isEmpty()) {
                                Text(group.name)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(group.name)
                                    if (groupFavorites.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        groupFavorites.forEach { fav ->
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                                tint = Color(0xFFFFB300)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = fav.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                    }
                                    if (excludedStores.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        excludedStores.forEach { store ->
                                            Text(
                                                text = "⊘ ${store.name}",
                                                textDecoration = TextDecoration.LineThrough,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
                explicitStores.forEach { store ->
                    InputChip(
                        selected = true,
                        onClick = onOpenStoreSelection,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (store.id in favoriteStoreIds) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = stringResource(R.string.common_favorite),
                                        modifier = Modifier.size(14.dp),
                                        tint = Color(0xFFFFB300)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(store.name)
                            }
                        }
                    )
                }
            }
        }
    }
}
