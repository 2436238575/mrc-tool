package org.example.mirrorchyan_ops.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.example.mirrorchyan_ops.ui.downloads.DownloadsScreen
import org.example.mirrorchyan_ops.ui.login.LoginScreen
import org.example.mirrorchyan_ops.ui.main.MainTab
import org.example.mirrorchyan_ops.ui.main.MainTabs
import org.example.mirrorchyan_ops.ui.main.MainViewModel

@Composable
fun MrcToolApp(viewModel: MainViewModel) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var detailCdk by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message, state.showLogin) {
        val message = state.message ?: return@LaunchedEffect
        if (state.showLogin) return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    when {
        state.showLogin -> {
            LoginScreen(
                state = state,
                onClose = viewModel::closeLogin,
                onTicketCaptured = viewModel::onTicketCaptured,
                onTokensCaptured = viewModel::onTokensCaptured,
                onLoginFailed = viewModel::onLoginFailed,
                onClearError = viewModel::clearLoginError,
            )
        }

        detailCdk != null -> {
            DownloadsScreen(
                cdk = detailCdk.orEmpty(),
                state = state,
                snackbarHostState = snackbarHostState,
                onBack = { detailCdk = null },
                onLoginClick = viewModel::openLogin,
                onRetry = viewModel::retryLogs,
                onToggleIp = viewModel::toggleIpVisibility,
                onLoad = viewModel::loadDownloads,
            )
        }

        else -> {
            MainTabs(
                state = state,
                snackbarHostState = snackbarHostState,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onInputChange = viewModel::onInputChange,
                onQuery = viewModel::query,
                onOpenDownloads = { detailCdk = it },
                onLoginClick = viewModel::openLogin,
                onLogoutClick = viewModel::logoutLocal,
                onRecoverClick = viewModel::requestRecover,
                onDismissRecover = viewModel::dismissRecoverDialog,
                onConfirmRecover = viewModel::confirmRecover,
                onChooseType = viewModel::chooseQueryType,
                onDismissTypeDialog = viewModel::dismissTypeDialog,
                onNotify = { message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                },
            )
        }
    }
}
