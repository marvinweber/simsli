package net.marvinweber.simsli.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import net.marvinweber.simsli.R
import net.marvinweber.simsli.ui.components.SimsliTopAppBarTitle
import net.marvinweber.simsli.ui.resolve
import net.marvinweber.simsli.ui.screens.onboarding.components.ConceptsPagerContent
import net.marvinweber.simsli.ui.screens.onboarding.components.CreateHouseholdContent
import net.marvinweber.simsli.ui.screens.onboarding.components.CreateOrJoinContent
import net.marvinweber.simsli.ui.screens.onboarding.components.JoinCodeContent
import net.marvinweber.simsli.ui.screens.onboarding.components.WelcomeContent

/**
 * Onboarding (SCREENS-5): welcome → core-concepts pager → create-or-join.
 * One route with an internal step machine ([OnboardingViewModel]); FIRST is the
 * start destination on a fresh install, REPLAY (from Settings) shows only
 * welcome + concepts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onNavigateToSignIn: () -> Unit,
    onNavigateHome: () -> Unit,
    onClose: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    BackHandler(enabled = uiState.step != OnboardingStep.WELCOME || uiState.mode == OnboardingMode.REPLAY) {
        viewModel.back()
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage
        if (message != null) {
            val text = message.resolve(context)
            snackbarHostState.showSnackbar(
                message = text,
                withDismissAction = true,
                duration = if (message.isError) SnackbarDuration.Long else SnackbarDuration.Short
            )
            viewModel.dismissStatusMessage()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                OnboardingEvent.NavigateHome -> onNavigateHome()
                OnboardingEvent.Close -> onClose()
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    when {
                        uiState.mode == OnboardingMode.REPLAY -> IconButton(onClick = viewModel::back) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.common_cancel)
                            )
                        }
                        uiState.step != OnboardingStep.WELCOME -> IconButton(onClick = viewModel::back) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.common_back)
                            )
                        }
                    }
                },
                title = {
                    SimsliTopAppBarTitle(
                        title = "",
                        isSyncing = false,
                        isOffline = false,
                        hasPendingWrites = false
                    )
                },
                actions = {
                    if (uiState.step == OnboardingStep.CONCEPTS) {
                        TextButton(onClick = viewModel::skipConcepts) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 8.dp),
                snackbar = { data ->
                    SwipeToDismissBox(
                        state = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value != SwipeToDismissBoxValue.Settled) {
                                    data.dismiss()
                                    true
                                } else {
                                    false
                                }
                            }
                        ),
                        backgroundContent = {},
                        enableDismissFromStartToEnd = true,
                        enableDismissFromEndToStart = true
                    ) {
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (uiState.step) {
                OnboardingStep.WELCOME -> WelcomeContent(onGetStarted = viewModel::next)
                OnboardingStep.CONCEPTS -> ConceptsPagerContent(
                    onNext = viewModel::next
                )
                OnboardingStep.CREATE_OR_JOIN -> CreateOrJoinContent(
                    onCreate = viewModel::next,
                    onJoin = onNavigateToSignIn
                )
                OnboardingStep.CREATE -> CreateHouseholdContent(
                    uiState = uiState,
                    onNameChange = viewModel::onHouseholdNameChange,
                    onUsePresetsChange = viewModel::onUsePresetsChange,
                    onCreate = {
                        keyboardController?.hide()
                        viewModel.createHousehold(context.getString(R.string.onboarding_household_name_default))
                    }
                )
                OnboardingStep.JOIN_CODE -> JoinCodeContent(
                    uiState = uiState,
                    onCodeChange = viewModel::onInviteCodeChange,
                    onJoin = {
                        keyboardController?.hide()
                        viewModel.joinHousehold()
                    }
                )
            }
        }
    }
}
