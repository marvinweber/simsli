package net.marvinweber.simsli.ui.screens.item.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import net.marvinweber.simsli.R

@Composable
fun DuplicateItemWarningDialog(
    matchedName: String,
    isSimilar: Boolean,
    isEditing: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (isSimilar) R.string.item_duplicate_similar_title else R.string.item_duplicate_exact_title))
        },
        text = {
            Text(
                when {
                    isSimilar && isEditing -> stringResource(R.string.item_duplicate_similar_save, matchedName)
                    isSimilar -> stringResource(R.string.item_duplicate_similar_add, matchedName)
                    isEditing -> stringResource(R.string.item_duplicate_exact_save, matchedName)
                    else -> stringResource(R.string.item_duplicate_exact_add, matchedName)
                }
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(if (isEditing) R.string.item_save_anyway else R.string.item_add_anyway))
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
fun DiscardChangesDialog(
    onDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.item_discard_title)) },
        text = { Text(stringResource(R.string.item_discard_text)) },
        confirmButton = {
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.item_discard_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.item_discard_keep))
            }
        }
    )
}

@Composable
fun DeleteItemDialog(
    itemName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.item_delete_title)) },
        text = {
            Text(stringResource(R.string.item_delete_text, itemName))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.common_delete))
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
fun CustomUnitDialog(
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unit_custom_dialog_title)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(stringResource(R.string.item_unit)) },
                placeholder = { Text(stringResource(R.string.unit_custom_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(input.trim()) },
                enabled = input.isNotBlank()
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
fun AddLinkDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var linkInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.item_add_link)) },
        text = {
            OutlinedTextField(
                value = linkInput,
                onValueChange = { linkInput = it },
                label = { Text(stringResource(R.string.common_url)) },
                placeholder = { Text("https://example.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = linkInput.trim()
                    if (trimmed.isNotBlank()) {
                        val normalized = if (!trimmed.startsWith("http://", ignoreCase = true) &&
                            !trimmed.startsWith("https://", ignoreCase = true)
                        ) {
                            "https://$trimmed"
                        } else {
                            trimmed
                        }
                        onConfirm(normalized)
                        onDismiss()
                    }
                },
                enabled = linkInput.isNotBlank()
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
