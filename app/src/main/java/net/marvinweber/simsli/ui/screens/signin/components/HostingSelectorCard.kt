package net.marvinweber.simsli.ui.screens.signin.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.marvinweber.simsli.BuildConfig
import net.marvinweber.simsli.R
import net.marvinweber.simsli.data.repository.EndpointHealth
import net.marvinweber.simsli.data.repository.EndpointStatus
import net.marvinweber.simsli.data.repository.HostingMode
import net.marvinweber.simsli.ui.text

/** Documentation link for self-hosters (placeholder until DOCS-1 ships GitHub Pages). */
private const val SELF_HOSTING_DOCS_URL = "https://github.com/marvinweber/simsli#readme"

@Composable
fun HostingSelectorCard(
    hostingMode: HostingMode,
    selfHostedUrlInput: String,
    probe: EndpointHealth?,
    onHostingModeChange: (HostingMode) -> Unit,
    onSelfHostedUrlChange: (String) -> Unit,
    onProbeUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val uriHandler = LocalUriHandler.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val selectedColors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                activeBorderColor = MaterialTheme.colorScheme.primary
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = hostingMode == HostingMode.CLOUD,
                    onClick = { onHostingModeChange(HostingMode.CLOUD) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = selectedColors,
                    icon = { }
                ) {
                    HostingSegmentContent(
                        icon = Icons.Outlined.Cloud,
                        labelRes = R.string.sign_in_hosting_cloud,
                        badgeRes = R.string.sign_in_beta_badge
                    )
                }
                SegmentedButton(
                    selected = hostingMode == HostingMode.SELF_HOSTED,
                    onClick = { onHostingModeChange(HostingMode.SELF_HOSTED) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = selectedColors,
                    icon = { }
                ) {
                    HostingSegmentContent(
                        icon = Icons.Outlined.Dns,
                        labelRes = R.string.sign_in_hosting_selfhosted,
                        badgeRes = R.string.sign_in_selfhosted_badge
                    )
                }
            }

            if (hostingMode == HostingMode.CLOUD) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.sign_in_cloud_beta_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.sign_in_cloud_endpoint, BuildConfig.SERVER_URL),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.sign_in_selfhosted_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = selfHostedUrlInput,
                    onValueChange = onSelfHostedUrlChange,
                    label = { Text(stringResource(R.string.sign_in_server_url_label)) },
                    placeholder = { Text("https://simsli.example.com") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Dns, contentDescription = null)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            onProbeUrl()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                ServerProbeRow(
                    probe = probe,
                    onCheck = onProbeUrl
                )

                TextButton(onClick = { uriHandler.openUri(SELF_HOSTING_DOCS_URL) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_in_docs_link))
                }
            }
        }
    }
}

/** Icon + label with a small, muted badge chip beneath (cloud: closed beta, self-hosted: open). */
@Composable
private fun HostingSegmentContent(icon: ImageVector, @StringRes labelRes: Int, @StringRes badgeRes: Int) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(
                stringResource(labelRes),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp)
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = stringResource(badgeRes),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun ServerProbeRow(
    probe: EndpointHealth?,
    onCheck: () -> Unit
) {
    if (probe == null) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        when (probe.status) {
            EndpointStatus.CHECKING -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            }
            EndpointStatus.ONLINE -> {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            probe.detail?.let { detail ->
                Text(
                    text = detail.text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (probe.status == EndpointStatus.ONLINE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
            if (probe.status == EndpointStatus.ONLINE) {
                val modeLabel = if (probe.serverMode == "cloud") {
                    stringResource(R.string.settings_cloud_mode)
                } else {
                    stringResource(R.string.settings_selfhosted_mode)
                }
                Text(
                    text = stringResource(
                        R.string.settings_server_line,
                        probe.serverVersion.orEmpty(),
                        probe.apiVersion?.toString().orEmpty(),
                        modeLabel
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        if (probe.registrationOpen) {
                            R.string.sign_in_registration_open
                        } else {
                            R.string.sign_in_registration_invite_only
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (probe.status != EndpointStatus.CHECKING) {
            TextButton(onClick = onCheck) {
                Text(stringResource(R.string.sign_in_check_server))
            }
        }
    }
}
