package net.marvinweber.simsli.ui.screens.settings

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
import net.marvinweber.simsli.BuildConfig
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.components.SimsliTopAppBarTitle
import net.marvinweber.simsli.ui.resolve
import net.marvinweber.simsli.ui.screens.settings.components.AboutSettingsCard
import net.marvinweber.simsli.ui.screens.settings.components.DeveloperSettingsCards
import net.marvinweber.simsli.ui.screens.settings.components.HouseholdSettingsCard
import net.marvinweber.simsli.ui.screens.settings.components.SettingsSectionHeader
import net.marvinweber.simsli.ui.screens.settings.components.SignedInAccountCard
import net.marvinweber.simsli.ui.screens.settings.components.SignedOutAccountCard
import net.marvinweber.simsli.ui.screens.settings.dialogs.SeedDemoConfirmDialog
import net.marvinweber.simsli.ui.screens.settings.dialogs.SignOutConfirmDialog

/**
 * Pushed Account & Settings screen (SCREENS-4):
 * Opened from the top-right household circle button across top tabs.
 * Contains user login/status, household summary linking to HouseholdScreen,
 * cloud sync trigger, about information, and developer options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHousehold: () -> Unit,
    onNavigateToHouseholdStatistics: () -> Unit,
    onNavigateToSignIn: () -> Unit,
    onNavigateToGuide: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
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
                        title = stringResource(R.string.settings),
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

        if (uiState.showSignOutConfirm) {
            SignOutConfirmDialog(
                onConfirm = viewModel::confirmSignOut,
                onDismiss = viewModel::dismissSignOut
            )
        }

        if (uiState.showSeedConfirm) {
            SeedDemoConfirmDialog(
                onConfirm = viewModel::confirmSeedDemo,
                onDismiss = viewModel::dismissSeedDemo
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
            // --- User / Login Info Section ---
            if (uiState.isSignedIn) {
                SettingsSectionHeader(stringResource(R.string.settings_section_account))
                SignedInAccountCard(
                    uiState = uiState,
                    onSignOutClick = viewModel::startSignOut
                )
            } else {
                SettingsSectionHeader(stringResource(R.string.settings_section_account_sync))
                SignedOutAccountCard(
                    onNavigateToSignIn = onNavigateToSignIn
                )
            }

            // --- Household Info Section ---
            SettingsSectionHeader(stringResource(R.string.settings_section_household))
            HouseholdSettingsCard(
                uiState = uiState,
                isSyncing = isSyncing,
                onNavigateToHousehold = onNavigateToHousehold,
                onNavigateToHouseholdStatistics = onNavigateToHouseholdStatistics,
                onSyncNow = viewModel::syncNow
            )

            // --- About Simsli Section ---
            SettingsSectionHeader(stringResource(R.string.settings_section_about))
            AboutSettingsCard(
                uiState = uiState,
                context = context,
                clipboard = clipboard,
                scope = scope,
                snackbarHostState = snackbarHostState,
                onCheckEndpointHealth = viewModel::checkEndpointHealth,
                onNavigateToGuide = onNavigateToGuide
            )

            // --- Developer Section (Debug only) ---
            if (BuildConfig.DEBUG) {
                SettingsSectionHeader(stringResource(R.string.settings_section_dev_options))
                DeveloperSettingsCards(
                    uiState = uiState,
                    context = context,
                    clipboard = clipboard,
                    scope = scope,
                    snackbarHostState = snackbarHostState,
                    onStartSeedDemo = viewModel::startSeedDemo,
                    onGetSyncDiagnostics = viewModel::syncDiagnosticsSnapshot
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
