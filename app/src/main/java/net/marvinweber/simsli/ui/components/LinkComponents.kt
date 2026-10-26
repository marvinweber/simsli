package net.marvinweber.simsli.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemLink

object LinkUtils {
    // Regex matching http://, https://, or www. links
    val URL_REGEX = Regex(
        """(?i)(?:https?://|\bwww\.)[a-z0-9]+(?:[-._][a-z0-9]+)*\.[a-z]{2,}(?::[0-9]{1,5})?(?:/[^\s<>"{}|\\^`\[\]]*)?"""
    )

    data class StripResult(
        val remainingText: String,
        val extractedUrls: List<String>
    )

    fun extractUrls(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        return URL_REGEX.findAll(text)
            .map { match ->
                val raw = match.value.trimEnd('.', ',', ';', ':', ')', '>', ']', '}')
                if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
            }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    /**
     * Extracts all URLs from the text, strips them out, and returns the cleaned text
     * along with the extracted URLs.
     */
    fun stripUrls(text: String): StripResult {
        val matches = URL_REGEX.findAll(text).toList()
        if (matches.isEmpty()) {
            return StripResult(text, emptyList())
        }

        var result = text
        val urls = mutableListOf<String>()
        for (match in matches.reversed()) {
            val raw = match.value.trimEnd('.', ',', ';', ':', ')', '>', ']', '}')
            val normalized = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
            urls.add(0, normalized)
            val range = match.range.first until (match.range.first + raw.length)
            result = result.removeRange(range)
        }

        val cleanedText = result.lines()
            .map { it.replace(Regex("""[ \t]{2,}"""), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
        return StripResult(cleanedText, urls.distinct())
    }

    fun containsLink(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return URL_REGEX.containsMatchIn(text)
    }

    fun getHost(url: String): String {
        return try {
            val normalized = if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                url
            } else {
                "https://$url"
            }
            val javaUri = java.net.URI(normalized)
            val host = javaUri.host.orEmpty()
            if (host.startsWith("www.", ignoreCase = true)) host.substring(4) else host
        } catch (_: Exception) {
            try {
                val uri = Uri.parse(url)
                val host = uri.host.orEmpty()
                if (host.startsWith("www.", ignoreCase = true)) host.substring(4) else host
            } catch (_: Exception) {
                ""
            }
        }
    }

    /** Chip label for a link: formatted title, falling back to a localized "Link" when host and title are blank. */
    fun formatLinkLabel(context: Context, url: String, title: String?): String =
        formatLinkTitle(url, title).ifBlank { context.getString(R.string.common_link) }

    fun formatLinkTitle(url: String, title: String?): String {
        val host = getHost(url)
        if (title.isNullOrBlank()) {
            return host
        }
        val truncatedTitle = if (title.trim().length > 30) {
            title.trim().take(27).trimEnd() + "..."
        } else {
            title.trim()
        }
        return if (host.isNotBlank()) {
            "$host — $truncatedTitle"
        } else {
            truncatedTitle
        }
    }

    /**
     * Formats text containing links for compact single-line summaries,
     * replacing full URLs with their host names (or "Link").
     */
    fun formatTextWithLinksForSummary(text: String): String {
        val matches = URL_REGEX.findAll(text).toList()
        if (matches.isEmpty()) return text
        var result = text
        for (match in matches.reversed()) {
            val raw = match.value.trimEnd('.', ',', ';', ':', ')', '>', ']', '}')
            val host = getHost(raw)
            val replacement = host.ifBlank { "Link" }
            val range = match.range.first until (match.range.first + raw.length)
            result = result.replaceRange(range, replacement)
        }
        return result
    }
}

data class LinkInfo(
    val url: String,
    val host: String,
    val label: String,
    val appIcon: Drawable? = null,
    val faviconUrl: String? = null
)

fun resolveLinkInfo(context: Context, url: String): LinkInfo {
    val uri = try {
        Uri.parse(url)
    } catch (_: Exception) {
        return LinkInfo(url = url, host = "", label = context.getString(R.string.common_link))
    }
    val host = LinkUtils.getHost(url)
    val pm = context.packageManager
    val viewIntent = Intent(Intent.ACTION_VIEW, uri)

    val resolveInfo = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(viewIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    } catch (_: Exception) {
        null
    }

    // Query generic browsers to identify if target is a specialized native app (Amazon, YouTube, etc.)
    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
    val browserPackages = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(browserIntent, PackageManager.ResolveInfoFlags.of(0))
                .map { it.activityInfo.packageName }
                .toSet()
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(browserIntent, 0)
                .map { it.activityInfo.packageName }
                .toSet()
        }
    } catch (_: Exception) {
        emptySet()
    }

    val targetPackage = resolveInfo?.activityInfo?.packageName
    val isDedicatedApp = targetPackage != null &&
        targetPackage != "android" &&
        !browserPackages.contains(targetPackage)

    return if (isDedicatedApp) {
        val appName = try {
            resolveInfo.loadLabel(pm).toString()
        } catch (_: Exception) {
            host.ifBlank { "Open" }
        }
        val appIcon = try {
            resolveInfo.loadIcon(pm)
        } catch (_: Exception) {
            null
        }
        LinkInfo(
            url = url,
            host = host,
            label = appName,
            appIcon = appIcon,
            faviconUrl = null
        )
    } else {
        val faviconUrl = if (host.isNotBlank()) {
            val scheme = if (uri.scheme.isNullOrBlank()) "https" else uri.scheme
            "$scheme://$host/favicon.ico"
        } else {
            null
        }
        LinkInfo(
            url = url,
            host = host,
            label = host.ifBlank { "Link" },
            appIcon = null,
            faviconUrl = faviconUrl
        )
    }
}

@Composable
fun LinkChip(
    url: String,
    title: String? = null,
    onRemove: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val linkInfo = remember(url, context) {
        resolveLinkInfo(context, url)
    }

    val chipLabel = remember(url, title, linkInfo.appIcon, linkInfo.label) {
        if (!title.isNullOrBlank()) {
            LinkUtils.formatLinkLabel(context, url, title)
        } else if (linkInfo.appIcon != null) {
            linkInfo.label
        } else {
            LinkUtils.formatLinkLabel(context, url, null)
        }
    }

    AssistChip(
        onClick = {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, context.getString(R.string.common_could_not_open_link), Toast.LENGTH_SHORT).show()
            }
        },
        leadingIcon = {
            if (linkInfo.appIcon != null) {
                AsyncImage(
                    model = linkInfo.appIcon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            } else if (!linkInfo.faviconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = linkInfo.faviconUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    error = rememberVectorPainter(Icons.Default.Link),
                    placeholder = rememberVectorPainter(Icons.Default.Link)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        label = {
            Text(
                text = chipLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = {
            if (onEdit != null) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.common_edit_link),
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.common_remove_link),
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.common_open_link),
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        modifier = modifier
    )
}

@Composable
fun ItemLinkChipsRow(
    links: List<ItemLink>,
    onRemove: ((ItemLink) -> Unit)? = null,
    onEdit: ((ItemLink) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (links.isEmpty()) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        links.forEach { link ->
            LinkChip(
                url = link.url,
                title = link.title,
                onRemove = onRemove?.let { { it(link) } },
                onEdit = onEdit?.let { { it(link) } }
            )
        }
    }
}

@Composable
fun EditLinkDialog(
    initialUrl: String,
    initialTitle: String? = null,
    onConfirm: (newUrl: String, newTitle: String?) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var title by remember { mutableStateOf(initialTitle.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.item_edit_link_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.item_link_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.item_link_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = url.trim()
                    if (trimmedUrl.isNotBlank()) {
                        val normalizedUrl = if (!trimmedUrl.startsWith("http://", ignoreCase = true) &&
                            !trimmedUrl.startsWith("https://", ignoreCase = true)
                        ) {
                            "https://$trimmedUrl"
                        } else {
                            trimmedUrl
                        }
                        onConfirm(normalizedUrl, title.trim().ifBlank { null })
                        onDismiss()
                    }
                },
                enabled = url.isNotBlank()
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(stringResource(R.string.common_delete_link))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    )
}

/**
 * Renders read-only text (such as item catalog notes or comments) with URLs replaced by
 * interactive LinkChips inline where they appear in the text.
 */
@Composable
fun NoteWithLinkChips(
    text: String,
    links: List<ItemLink> = emptyList(),
    onEdit: ((ItemLink) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return

    if (!LinkUtils.containsLink(text)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = modifier
        )
        return
    }

    val paragraphs = text.split("\n")
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        paragraphs.forEach { paragraph ->
            if (paragraph.isBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
            } else if (!LinkUtils.containsLink(paragraph)) {
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                val matches = LinkUtils.URL_REGEX.findAll(paragraph).toList()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var lastIndex = 0
                    for (match in matches) {
                        val raw = match.value.trimEnd('.', ',', ';', ':', ')', '>', ']', '}')
                        val matchStart = match.range.first
                        val matchEnd = matchStart + raw.length
                        if (matchStart > lastIndex) {
                            val textBefore = paragraph.substring(lastIndex, matchStart)
                            textBefore.split(Regex("""\s+""")).filter { it.isNotEmpty() }.forEach { word ->
                                Text(
                                    text = word,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        val normalized = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
                        val matchingLink = links.firstOrNull { it.url.equals(normalized, ignoreCase = true) }
                            ?: ItemLink(url = normalized, title = null)
                        LinkChip(
                            url = normalized,
                            title = matchingLink.title,
                            onEdit = onEdit?.let { editFn -> { editFn(matchingLink) } },
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        lastIndex = matchEnd
                    }
                    if (lastIndex < paragraph.length) {
                        val textAfter = paragraph.substring(lastIndex)
                        textAfter.split(Regex("""\s+""")).filter { it.isNotEmpty() }.forEach { word ->
                            Text(
                                text = word,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LinkChipsRow(
    urls: List<String>,
    modifier: Modifier = Modifier
) {
    if (urls.isEmpty()) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        urls.forEach { url ->
            LinkChip(url = url)
        }
    }
}

/**
 * An editable text area with integrated inline link chip preview.
 * When not in edit mode, displays text with interactive link chips in-flow and a small edit pencil.
 * When in edit mode, displays an OutlinedTextField with a "Done" checkmark button.
 * Tapping outside the field or pressing the checkmark closes edit mode.
 */
@Composable
fun EditableNoteFieldWithLinks(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    links: List<ItemLink> = emptyList(),
    onEditLink: ((ItemLink) -> Unit)? = null,
    label: String? = null,
    onLinkDetected: ((String) -> Unit)? = null,
    borderless: Boolean = false,
    minLines: Int = 2,
    maxLines: Int = 4,
    modifier: Modifier = Modifier
) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var hasBeenFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    val knownUrls = remember(links) {
        (links.map { it.url.lowercase() } + LinkUtils.extractUrls(value).map { it.lowercase() }).toMutableSet()
    }

    fun checkForNewLinks(currentText: String) {
        val urls = LinkUtils.extractUrls(currentText)
        urls.forEach { url ->
            if (knownUrls.add(url.lowercase())) {
                val host = LinkUtils.getHost(url).ifBlank { url }
                Toast.makeText(context, context.getString(R.string.link_detected, host), Toast.LENGTH_SHORT).show()
                onLinkDetected?.invoke(url)
            }
        }
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    if (isEditing) {
        OutlinedTextField(
            value = value,
            onValueChange = { newText ->
                val oldText = value
                onValueChange(newText)
                val hasNewWhitespace = newText.length > oldText.length &&
                    newText.takeLast(newText.length - oldText.length).any { it.isWhitespace() }
                if (hasNewWhitespace) {
                    checkForNewLinks(newText)
                }
            },
            label = label?.let { { Text(it) } },
            placeholder = { Text(placeholder) },
            modifier = modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        hasBeenFocused = true
                    } else if (hasBeenFocused) {
                        checkForNewLinks(value)
                        isEditing = false
                        hasBeenFocused = false
                    }
                },
            shape = RoundedCornerShape(12.dp),
            minLines = minLines,
            maxLines = maxLines,
            trailingIcon = {
                IconButton(
                    onClick = {
                        checkForNewLinks(value)
                        focusManager.clearFocus()
                        isEditing = false
                        hasBeenFocused = false
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.common_done),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            colors = if (borderless) {
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            } else {
                OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            }
        )
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (!borderless) {
                        Modifier
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 8.dp)
                    } else {
                        Modifier.padding(vertical = 4.dp)
                    }
                )
                .clickable {
                    hasBeenFocused = false
                    isEditing = true
                },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 4.dp, end = 8.dp)
            ) {
                if (value.isBlank()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                } else {
                    NoteWithLinkChips(
                        text = value,
                        links = links,
                        onEdit = onEditLink
                    )
                }
            }
            IconButton(
                onClick = {
                    hasBeenFocused = false
                    isEditing = true
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.common_edit),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
