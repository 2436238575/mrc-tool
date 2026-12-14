@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package org.example.mirrorchyan_ops.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import org.example.mirrorchyan_ops.domain.QueryType

enum class MainTab(val label: String) {
    HOME("首页"),
    MINE("我的"),
}

@Composable
fun MainTabs(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onInputChange: (String) -> Unit,
    onQuery: () -> Unit,
    onOpenDownloads: (String) -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onRecoverClick: () -> Unit,
    onDismissRecover: () -> Unit,
    onConfirmRecover: () -> Unit,
    onChooseType: (QueryType) -> Unit,
    onDismissTypeDialog: () -> Unit,
    onNotify: (String) -> Unit,
) {
    key(selectedTab) {
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        val isHome = selectedTab == MainTab.HOME

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                MediumFlexibleTopAppBar(
                    title = {
                        Text(if (isHome) "MirrorChyan" else "我的")
                    },
                    subtitle = {
                        Text(if (isHome) "订单与 CDK 工具" else "GitHub 账户与 ops 权限")
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                ShortNavigationBar {
                    ShortNavigationBarItem(
                        selected = isHome,
                        onClick = { onSelectTab(MainTab.HOME) },
                        icon = {
                            Icon(
                                imageVector = if (isHome) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = null,
                            )
                        },
                        label = { Text(MainTab.HOME.label) },
                    )
                    ShortNavigationBarItem(
                        selected = !isHome,
                        onClick = { onSelectTab(MainTab.MINE) },
                        icon = {
                            Icon(
                                imageVector = if (isHome) Icons.Outlined.Person else Icons.Filled.Person,
                                contentDescription = null,
                            )
                        },
                        label = { Text(MainTab.MINE.label) },
                    )
                }
            },
        ) { innerPadding ->
            if (isHome) {
                HomeScreen(
                    state = state,
                    contentPadding = innerPadding,
                    scrollBehavior = scrollBehavior,
                    onInputChange = onInputChange,
                    onQuery = onQuery,
                    onOpenDownloads = onOpenDownloads,
                    onLoginClick = onLoginClick,
                    onRecoverClick = onRecoverClick,
                    onDismissRecover = onDismissRecover,
                    onConfirmRecover = onConfirmRecover,
                    onChooseType = onChooseType,
                    onDismissTypeDialog = onDismissTypeDialog,
                    onNotify = onNotify,
                )
            } else {
                MineScreen(
                    state = state,
                    contentPadding = innerPadding,
                    scrollBehavior = scrollBehavior,
                    onLoginClick = onLoginClick,
                    onLogoutClick = onLogoutClick,
                )
            }
        }
    }
}
