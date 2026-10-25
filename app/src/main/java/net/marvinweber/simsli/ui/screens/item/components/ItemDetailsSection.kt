package net.marvinweber.simsli.ui.screens.item.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.UnitPresets
import net.marvinweber.simsli.ui.components.unitPresetLabel

@Composable
fun ItemDetailsSection(
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    itemDefaultUnit: String,
    onSelectUnit: (String) -> Unit,
    onOpenCustomUnitDialog: () -> Unit,
    isExistingItem: Boolean,
    itemType: ItemType,
    onPromoteToPermanent: () -> Unit,
    modifier: Modifier = Modifier
) {
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        DetailCard(
            title = stringResource(R.string.item_section_details)
        ) {
            // Category: full-width row opening the dropdown
            Box {
                val selectedCategory = categories.find { it.id == selectedCategoryId }
                val categoryLabel = if (selectedCategory != null) {
                    if (!selectedCategory.emoji.isNullOrBlank()) "${selectedCategory.emoji} ${selectedCategory.name}" else selectedCategory.name
                } else {
                    stringResource(R.string.item_category_none)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { categoryMenuExpanded = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.item_category),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = categoryLabel, style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = categoryMenuExpanded,
                    onDismissRequest = { categoryMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.item_category_none)) },
                        onClick = {
                            onSelectCategory(null)
                            categoryMenuExpanded = false
                        },
                        leadingIcon = {
                            if (selectedCategoryId == null) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    )
                    categories.forEach { category ->
                        DropdownMenuItem(
                            text = {
                                val catText = if (!category.emoji.isNullOrBlank()) "${category.emoji} ${category.name}" else category.name
                                Text(catText)
                            },
                            onClick = {
                                onSelectCategory(category.id)
                                categoryMenuExpanded = false
                            },
                            leadingIcon = {
                                if (selectedCategoryId == category.id) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            // Default unit (optional, ITEM-5): dropdown like category
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box {
                    val isPreset = UnitPresets.ALL.any { it.equals(itemDefaultUnit, ignoreCase = true) }
                    val unitLabel = when {
                        itemDefaultUnit.isBlank() -> stringResource(R.string.unit_none)
                        isPreset -> unitPresetLabel(UnitPresets.ALL.first { it.equals(itemDefaultUnit, ignoreCase = true) })
                        else -> itemDefaultUnit
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { unitMenuExpanded = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.item_unit),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = unitLabel, style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.unit_none)) },
                            onClick = {
                                onSelectUnit("")
                                unitMenuExpanded = false
                            },
                            leadingIcon = {
                                if (itemDefaultUnit.isBlank()) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        )
                        UnitPresets.ALL.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(unitPresetLabel(preset)) },
                                onClick = {
                                    onSelectUnit(preset)
                                    unitMenuExpanded = false
                                },
                                leadingIcon = {
                                    if (itemDefaultUnit.equals(preset, ignoreCase = true)) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isPreset || itemDefaultUnit.isBlank()) stringResource(R.string.unit_custom)
                                    else stringResource(R.string.unit_edit_custom)
                                )
                            },
                            onClick = {
                                unitMenuExpanded = false
                                onOpenCustomUnitDialog()
                            }
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.item_unit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Item type: only show for existing ONE_TIME items to allow promoting to permanent
        if (isExistingItem && itemType == ItemType.ONE_TIME) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.item_one_time_banner),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.item_one_time_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onPromoteToPermanent,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.item_promote_permanent))
                    }
                }
            }
        }
    }
}
