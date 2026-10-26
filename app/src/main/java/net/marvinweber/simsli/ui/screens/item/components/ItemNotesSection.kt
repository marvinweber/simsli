package net.marvinweber.simsli.ui.screens.item.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemLink
import net.marvinweber.simsli.ui.components.ItemLinkChipsRow
import net.marvinweber.simsli.ui.components.LinkUtils
import net.marvinweber.simsli.ui.components.NoteWithLinkChips

@Composable
fun ItemNotesSection(
    notes: String,
    onNotesChange: (String) -> Unit,
    onLinkDetected: (String) -> Unit,
    links: List<ItemLink>,
    onEditLink: (ItemLink) -> Unit,
    onOpenAddLinkDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var hasBeenFocused by remember { mutableStateOf(false) }

    val knownUrls = remember(links) {
        (links.map { it.url.lowercase() } + LinkUtils.extractUrls(notes).map { it.lowercase() }).toMutableSet()
    }

    fun checkForNewLinks(currentText: String) {
        val urls = LinkUtils.extractUrls(currentText)
        urls.forEach { url ->
            if (knownUrls.add(url.lowercase())) {
                val host = LinkUtils.getHost(url).ifBlank { url }
                Toast.makeText(context, context.getString(R.string.link_detected, host), Toast.LENGTH_SHORT).show()
                onLinkDetected(url)
            }
        }
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    DetailCard(
        title = stringResource(R.string.item_section_notes),
        action = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val editDoneDescription = stringResource(if (isEditing) R.string.common_done else R.string.common_edit)
                TextButton(
                    onClick = {
                        if (isEditing) {
                            focusManager.clearFocus()
                            checkForNewLinks(notes)
                            isEditing = false
                            hasBeenFocused = false
                        } else {
                            hasBeenFocused = false
                            isEditing = true
                        }
                    },
                    modifier = Modifier
                        .height(30.dp)
                        .clearAndSetSemantics {
                            contentDescription = editDoneDescription
                            role = Role.Button
                        },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    if (isEditing) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.common_done),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.common_edit),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                VerticalDivider(
                    modifier = Modifier
                        .height(16.dp)
                        .padding(horizontal = 2.dp)
                )

                val addLinkDescription = stringResource(R.string.item_add_link)
                TextButton(
                    onClick = onOpenAddLinkDialog,
                    modifier = Modifier
                        .height(30.dp)
                        .clearAndSetSemantics {
                            contentDescription = addLinkDescription
                            role = Role.Button
                        },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(stringResource(R.string.common_link), style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        modifier = modifier
    ) {
        // Notes editing / preview area
        if (isEditing) {
            OutlinedTextField(
                value = notes,
                onValueChange = { newText ->
                    val oldText = notes
                    onNotesChange(newText)
                    val hasNewWhitespace = newText.length > oldText.length &&
                        newText.takeLast(newText.length - oldText.length).any { it.isWhitespace() }
                    if (hasNewWhitespace) {
                        checkForNewLinks(newText)
                    }
                },
                placeholder = { Text(stringResource(R.string.item_notes_placeholder)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            hasBeenFocused = true
                        } else if (hasBeenFocused) {
                            checkForNewLinks(notes)
                            isEditing = false
                            hasBeenFocused = false
                        }
                    },
                shape = RoundedCornerShape(12.dp),
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        hasBeenFocused = false
                        isEditing = true
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    if (notes.isBlank()) {
                        Text(
                            text = stringResource(R.string.item_notes_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    } else {
                        NoteWithLinkChips(
                            text = notes,
                            links = links,
                            onEdit = onEditLink
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )

        // Links section
        val noteUrls = remember(notes) { LinkUtils.extractUrls(notes).map { it.lowercase() }.toSet() }
        val remainingLinks = remember(links, noteUrls) {
            links.filterNot { it.url.lowercase() in noteUrls }
        }

        if (remainingLinks.isNotEmpty()) {
            ItemLinkChipsRow(
                links = remainingLinks,
                onEdit = onEditLink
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
