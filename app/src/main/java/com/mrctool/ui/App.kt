package com.mrctool.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mrctool.ui.login.LoginScreen
import com.mrctool.ui.main.MainScreen
import com.mrctool.ui.main.MainViewModel

@Composable
fun MrcToolApp(viewModel: MainViewModel) {
    val state by viewModel.ui.collectAsStateWithLifecycle()

    if (state.showLogin) {
        LoginScreen(
            state = state,
            onClose = viewModel::closeLogin,
            onTicketCaptured = viewModel::onTicketCaptured,
            onTokensCaptured = viewModel::onTokensCaptured,
            onLoginFailed = viewModel::onLoginFailed,
            onClearError = viewModel::clearLoginError,
        )
    } else {
        MainScreen(
            state = state,
            onInputChange = viewModel::onInputChange,
            onTypeOverride = viewModel::onTypeOverride,
            onQuery = viewModel::query,
            onRetryLogs = viewModel::retryLogs,
            onLoginClick = viewModel::openLogin,
            onLogoutClick = viewModel::logoutLocal,
            onRecoverClick = viewModel::requestRecover,
            onDismissRecover = viewModel::dismissRecoverDialog,
            onConfirmRecover = viewModel::confirmRecover,
            onChooseType = viewModel::chooseQueryType,
            onDismissTypeDialog = viewModel::dismissTypeDialog,
            onConsumeMessage = viewModel::consumeMessage,
        )
    }
}
