package net.marvinweber.simsli.ui.screens.item.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemLink
import net.marvinweber.simsli.ui.components.ItemLinkChipsRow

@Composable
fun ItemNotesSection(
    notes: String,
    onNotesChange: (String) -> Unit,
    links: List<ItemLink>,
    onRemoveLink: (ItemLink) -> Unit,
    onOpenAddLinkDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    DetailCard(
        title = stringResource(R.string.item_section_notes),
        action = {
            TextButton(
                onClick = onOpenAddLinkDialog,
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.item_add_link), style = MaterialTheme.typography.labelMedium)
            }
        },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            placeholder = { Text(stringResource(R.string.item_notes_placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent
            )
        )

        if (links.isNotEmpty()) {
            ItemLinkChipsRow(
                links = links,
                onRemove = onRemoveLink
            )
        } else {
            Text(
                text = stringResource(R.string.item_links_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}
