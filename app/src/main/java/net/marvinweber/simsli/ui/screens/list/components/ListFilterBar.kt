package net.marvinweber.simsli.ui.screens.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.CategoryFilter
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreFilter
import net.marvinweber.simsli.domain.model.StoreGroup

@Composable
fun ListFilterBar(
    stores: List<Store>,
    storeGroups: List<StoreGroup>,
    categories: List<Category>,
    storeFilter: StoreFilter,
    categoryFilter: CategoryFilter,
    favoriteFilter: Boolean = false,
    hasSearchQuery: Boolean = false,
    onStoreFilterSelected: (StoreFilter) -> Unit,
    onCategoryFilterSelected: (CategoryFilter) -> Unit,
    onToggleFavoriteFilter: () -> Unit = {},
    onAddClick: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFiltered =
        storeFilter !is StoreFilter.All || categoryFilter !is CategoryFilter.All || hasSearchQuery || favoriteFilter

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Static (+) FAB on the left
            FloatingActionButton(
                onClick = onAddClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.common_add_items))
            }

            Spacer(modifier = Modifier.width(8.dp))

            VerticalDivider(
                modifier = Modifier.height(28.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Horizontally scrollable filters
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StoreFilterChip(
                    stores = stores,
                    storeGroups = storeGroups,
                    selectedFilter = storeFilter,
                    favoriteFilter = favoriteFilter,
                    onFilterSelected = onStoreFilterSelected,
                    onToggleFavoriteFilter = onToggleFavoriteFilter
                )

                CategoryFilterChip(
                    categories = categories,
                    selectedFilter = categoryFilter,
                    onFilterSelected = onCategoryFilterSelected
                )
            }

            // Static (✕) reset button on the right, only visible when filters are active
            AnimatedVisibility(
                visible = isFiltered,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    VerticalDivider(
                        modifier = Modifier.height(28.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledTonalIconButton(
                        onClick = onResetFilters,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.list_clear_filters),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Store filter chip with its tree menu (LIST-5, STORE-7): each store group as a
 * selectable parent row with its stores nested beneath, ungrouped stores at the
 * top level, then "No Store" and "No Filter". A group row filters to items whose
 * effective store set intersects the group's member stores.
 */
@Composable
private fun StoreFilterChip(
    stores: List<Store>,
    storeGroups: List<StoreGroup>,
    selectedFilter: StoreFilter,
    favoriteFilter: Boolean,
    onFilterSelected: (StoreFilter) -> Unit,
    onToggleFavoriteFilter: () -> Unit
) {
    val canFavorite = selectedFilter is StoreFilter.ByStore || selectedFilter is StoreFilter.ByGroup
    FilterMenuChip(
        label = when (selectedFilter) {
            is StoreFilter.All -> stringResource(R.string.list_filter_store)
            is StoreFilter.ByStore -> stores.firstOrNull { it.id == selectedFilter.storeId }?.name ?: stringResource(R.string.list_filter_store)
            is StoreFilter.ByGroup -> storeGroups.firstOrNull { it.id == selectedFilter.groupId }?.name ?: stringResource(R.string.list_filter_store)
            is StoreFilter.NoStore -> stringResource(R.string.list_filter_no_store)
        },
        selected = selectedFilter !is StoreFilter.All,
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                if (canFavorite) {
                    Spacer(modifier = Modifier.width(4.dp))
                    VerticalDivider(
                        modifier = Modifier
                            .height(14.dp)
                            .width(1.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Checkbox,
                                onClickLabel = if (favoriteFilter) stringResource(R.string.list_show_all_stores) else stringResource(R.string.list_filter_by_favorites),
                                onClick = onToggleFavoriteFilter
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (favoriteFilter) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (favoriteFilter) stringResource(R.string.list_remove_favorites_filter) else stringResource(R.string.list_filter_favorites_only),
                            modifier = Modifier.size(18.dp),
                            tint = if (favoriteFilter) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { dismiss ->
        storeGroups.forEach { group ->
            val members = stores.filter { it.groupId == group.id }
            val groupSelected = selectedFilter is StoreFilter.ByGroup &&
                selectedFilter.groupId == group.id
            DropdownMenuItem(
                text = { Text(group.name, fontWeight = FontWeight.Medium) },
                leadingIcon = {
                    MenuLeadingIcon(icon = Icons.Outlined.Category, isSelected = groupSelected)
                },
                onClick = {
                    onFilterSelected(StoreFilter.ByGroup(group.id))
                    dismiss()
                }
            )
            members.forEach { store ->
                val isSelected = selectedFilter is StoreFilter.ByStore &&
                    selectedFilter.storeId == store.id
                DropdownMenuItem(
                    text = { Text(store.name) },
                    leadingIcon = {
                        MenuLeadingIcon(
                            icon = Icons.Outlined.Storefront,
                            isSelected = isSelected
                        )
                    },
                    onClick = {
                        onFilterSelected(StoreFilter.ByStore(store.id))
                        dismiss()
                    },
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
        stores.filter { it.groupId == null }.forEach { store ->
            val isSelected = selectedFilter is StoreFilter.ByStore &&
                selectedFilter.storeId == store.id
            DropdownMenuItem(
                text = { Text(store.name) },
                leadingIcon = {
                    MenuLeadingIcon(
                        icon = Icons.Outlined.Storefront,
                        isSelected = isSelected
                    )
                },
                onClick = {
                    onFilterSelected(StoreFilter.ByStore(store.id))
                    dismiss()
                }
            )
        }

        HorizontalDivider()

        val isNoStoreSelected = selectedFilter is StoreFilter.NoStore
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_filter_no_store)) },
            leadingIcon = {
                MenuLeadingIcon(
                    icon = Icons.Outlined.Block,
                    isSelected = isNoStoreSelected
                )
            },
            onClick = {
                onFilterSelected(StoreFilter.NoStore)
                dismiss()
            }
        )

        val isAllSelected = selectedFilter is StoreFilter.All
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_filter_no_filter)) },
            leadingIcon = {
                MenuLeadingIcon(
                    icon = Icons.Outlined.FilterAltOff,
                    isSelected = isAllSelected
                )
            },
            onClick = {
                onFilterSelected(StoreFilter.All)
                dismiss()
            }
        )
    }
}

/** Category filter chip with its dropdown menu (CAT-2, LIST-5). */
@Composable
private fun CategoryFilterChip(
    categories: List<Category>,
    selectedFilter: CategoryFilter,
    onFilterSelected: (CategoryFilter) -> Unit
) {
    FilterMenuChip(
        label = when (selectedFilter) {
            is CategoryFilter.All -> stringResource(R.string.list_filter_category)
            is CategoryFilter.ByCategory -> {
                val category = categories.firstOrNull { it.id == selectedFilter.categoryId }
                val emoji = category?.emoji?.takeIf { it.isNotBlank() }
                val name = category?.name ?: stringResource(R.string.list_filter_category)
                if (emoji != null) "$emoji $name" else name
            }
            is CategoryFilter.NoCategory -> stringResource(R.string.category_uncategorized)
        },
        selected = selectedFilter !is CategoryFilter.All
    ) { dismiss ->
        categories.forEach { category ->
            val isSelected = selectedFilter is CategoryFilter.ByCategory &&
                selectedFilter.categoryId == category.id
            val emoji = category.emoji?.takeIf { it.isNotBlank() }
            DropdownMenuItem(
                text = { Text(category.name) },
                leadingIcon = {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (emoji != null) {
                        Text(emoji)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Category,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                onClick = {
                    onFilterSelected(CategoryFilter.ByCategory(category.id))
                    dismiss()
                }
            )
        }

        HorizontalDivider()

        val isNoCategorySelected = selectedFilter is CategoryFilter.NoCategory
        DropdownMenuItem(
            text = { Text(stringResource(R.string.category_uncategorized)) },
            leadingIcon = {
                MenuLeadingIcon(
                    icon = Icons.Outlined.Block,
                    isSelected = isNoCategorySelected
                )
            },
            onClick = {
                onFilterSelected(CategoryFilter.NoCategory)
                dismiss()
            }
        )

        val isAllSelected = selectedFilter is CategoryFilter.All
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_filter_no_filter)) },
            leadingIcon = {
                MenuLeadingIcon(
                    icon = Icons.Outlined.FilterAltOff,
                    isSelected = isAllSelected
                )
            },
            onClick = {
                onFilterSelected(CategoryFilter.All)
                dismiss()
            }
        )
    }
}

/**
 * Shared chip with an attached dropdown menu. Clicking the chip toggles the
 * menu; selecting an option executes the caller's action and closes the menu.
 */
@Composable
private fun FilterMenuChip(
    label: String,
    selected: Boolean,
    trailingIcon: @Composable (() -> Unit)? = {
        Icon(
            imageVector = Icons.Default.KeyboardArrowUp,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    },
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = trailingIcon
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            menuContent { expanded = false }
        }
    }
}

/** Leading icon helper: shows a check if selected, or the item's custom icon otherwise. */
@Composable
private fun MenuLeadingIcon(icon: ImageVector?, isSelected: Boolean) {
    Box(modifier = Modifier.size(18.dp)) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
