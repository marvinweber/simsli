package net.marvinweber.simsli.ui.screens.household

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.components.SimsliTopAppBarTitle
import net.marvinweber.simsli.ui.resolve
import net.marvinweber.simsli.ui.screens.household.components.HouseholdMaintenanceCard
import net.marvinweber.simsli.ui.screens.household.components.HouseholdOverviewCard
import net.marvinweber.simsli.ui.screens.household.components.HouseholdSwitchCard
import net.marvinweber.simsli.ui.screens.household.dialogs.EditHouseholdDialog
import net.marvinweber.simsli.ui.screens.household.dialogs.FullResyncConfirmDialog
import net.marvinweber.simsli.ui.screens.household.dialogs.InviteDialog
import net.marvinweber.simsli.ui.screens.household.dialogs.JoinHouseholdDialog
import net.marvinweber.simsli.ui.screens.household.dialogs.JoinWarningDialog

/**
 * Pushed Household & Members screen (SCREENS-4):
 * Opened from Settings → Household row.
 * Contains household renaming, members list, invite generation, full resync,
 * and household switching.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHouseholdMembers: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HouseholdViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val hasPendingWrites by viewModel.hasPendingWrites.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage
        if (message != null) {
            val text = message.resolve(context)
            val actionLabel = if (message.isError) context.getString(R.string.common_copy) else null
            val result = snackbarHostState.showSnackbar(
                message = text,
                actionLabel = actionLabel,
                withDismissAction = true,
                duration = if (message.isError) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && message.isError) {
                clipboard.setClipEntry(
                    ClipData.newPlainText("Simsli error", text).toClipEntry()
                )
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.common_error_copied),
                    withDismissAction = true,
                    duration = SnackbarDuration.Short
                )
            }
            viewModel.dismissStatusMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                title = {
                    SimsliTopAppBarTitle(
                        title = stringResource(R.string.hh_title),
                        isSyncing = isSyncing,
                        isOffline = isOffline,
                        hasPendingWrites = hasPendingWrites
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { padding ->

        // --- Dialogs ---

        val renameValue = uiState.renameInput
        if (renameValue != null) {
            EditHouseholdDialog(
                renameValue = renameValue,
                currentName = uiState.householdName,
                currentIcon = uiState.householdIcon,
                currentCurrency = uiState.householdCurrency,
                isOwner = uiState.isOwner,
                isBusy = uiState.isBusy,
                onRenameChange = viewModel::onRenameChange,
                onConfirm = viewModel::confirmRename,
                onDismiss = viewModel::dismissRename
            )
        }

        val inviteCode = uiState.inviteCode
        val inviteDeepLink = uiState.inviteDeepLink ?: "simsli://invite/$inviteCode"
        if (inviteCode != null) {
            InviteDialog(
                inviteCode = inviteCode,
                inviteDeepLink = inviteDeepLink,
                context = context,
                clipboard = clipboard,
                scope = scope,
                snackbarHostState = snackbarHostState,
                onDismiss = viewModel::dismissInvite
            )
        }

        if (uiState.showFullResyncConfirm) {
            FullResyncConfirmDialog(
                onConfirm = viewModel::confirmFullResync,
                onDismiss = viewModel::dismissFullResync
            )
        }

        if (uiState.showJoinWarning) {
            JoinWarningDialog(
                pendingJoinCode = uiState.pendingJoinCode,
                isOwner = uiState.isOwner,
                householdName = uiState.householdName,
                onConfirm = viewModel::confirmJoinWarning,
                onDismiss = viewModel::dismissJoinWarning
            )
        }

        val joinValue = uiState.joinInput
        if (joinValue != null) {
            JoinHouseholdDialog(
                joinValue = joinValue,
                onJoinChange = viewModel::onJoinChange,
                onConfirm = viewModel::confirmJoin,
                onDismiss = viewModel::dismissJoin
            )
        }

        // --- Main Content ---

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // --- Household Overview & Edit Card ---
            HouseholdOverviewCard(
                uiState = uiState,
                context = context,
                clipboard = clipboard,
                scope = scope,
                snackbarHostState = snackbarHostState,
                onStartRename = { viewModel.startRename(uiState.householdName) },
                onNavigateToHouseholdMembers = onNavigateToHouseholdMembers,
                onStartInvite = viewModel::startInvite
            )

            // --- Maintenance & Sync Recovery Card ---
            if (uiState.isSignedIn) {
                HouseholdMaintenanceCard(
                    isBusy = uiState.isBusy,
                    isSyncing = isSyncing,
                    onStartFullResync = viewModel::startFullResync
                )
            }

            // --- Visually Separated: Join Another Household Card ---
            HouseholdSwitchCard(
                uiState = uiState,
                onNavigateToSettings = onNavigateToSettings,
                onStartJoin = viewModel::startJoin
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
