package org.example.mirrorchyan_ops.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.example.mirrorchyan_ops.ui.common.rememberM3Motion
import org.example.mirrorchyan_ops.ui.downloads.DownloadsScreen
import org.example.mirrorchyan_ops.ui.login.LoginScreen
import org.example.mirrorchyan_ops.ui.main.MainTab
import org.example.mirrorchyan_ops.ui.main.MainTabs
import org.example.mirrorchyan_ops.ui.main.MainViewModel

/** 应用级页面；[rank] 用于判断转场方向：序号变大视为前进。 */
private sealed interface AppScreen {
    val rank: Int

    data object Main : AppScreen {
        override val rank = 0
    }

    data class Downloads(val cdk: String) : AppScreen {
        override val rank = 1
    }

    data object Login : AppScreen {
        override val rank = 2
    }
}

@Composable
fun MrcToolApp(viewModel: MainViewModel) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val motion = rememberM3Motion()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var detailCdk by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message, state.showLogin) {
        val message = state.message ?: return@LaunchedEffect
        if (state.showLogin) return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    val openCdk = detailCdk
    val screen = when {
        state.showLogin -> AppScreen.Login
        openCdk != null -> AppScreen.Downloads(openCdk)
        else -> AppScreen.Main
    }

    AnimatedContent(
        targetState = screen,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            // 整屏转场前后尺寸一致，不挂 sizeTransform，避免两屏叠加期间逐帧重排。
            motion.horizontalScreen(fromEnd = targetState.rank > initialState.rank)
        },
        label = "AppScreen",
    ) { target ->
        when (target) {
            AppScreen.Login -> {
                LoginScreen(
                    state = state,
                    onClose = viewModel::closeLogin,
                    onTicketCaptured = viewModel::onTicketCaptured,
                    onTokensCaptured = viewModel::onTokensCaptured,
                    onLoginFailed = viewModel::onLoginFailed,
                    onClearError = viewModel::clearLoginError,
                )
            }

            is AppScreen.Downloads -> {
                DownloadsScreen(
                    cdk = target.cdk,
                    state = state,
                    snackbarHostState = snackbarHostState,
                    onBack = { detailCdk = null },
                    onLoginClick = viewModel::openLogin,
                    onRetry = viewModel::retryLogs,
                    onToggleIp = viewModel::toggleIpVisibility,
                    onLoad = viewModel::loadDownloads,
                )
            }

            AppScreen.Main -> {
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
}
