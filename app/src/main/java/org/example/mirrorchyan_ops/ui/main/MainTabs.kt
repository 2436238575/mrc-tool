@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package org.example.mirrorchyan_ops.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.example.mirrorchyan_ops.domain.QueryType
import org.example.mirrorchyan_ops.ui.common.M3Motion
import org.example.mirrorchyan_ops.ui.common.rememberM3Motion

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
    val isHome = selectedTab == MainTab.HOME
    val motion = rememberM3Motion()

    // 每个 Tab 各自保留列表滚动位置与顶栏折叠状态。
    val homeListState = rememberLazyListState()
    val mineListState = rememberLazyListState()
    val homeScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        state = rememberTopAppBarState(),
    )
    val mineScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        state = rememberTopAppBarState(),
    )
    val scrollBehavior = if (isHome) homeScrollBehavior else mineScrollBehavior

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    AnimatedTabText(
                        selectedTab = selectedTab,
                        motion = motion,
                        text = { tab -> if (tab == MainTab.HOME) "MirrorChyan" else "我的" },
                    )
                },
                subtitle = {
                    AnimatedTabText(
                        selectedTab = selectedTab,
                        motion = motion,
                        text = { tab ->
                            if (tab == MainTab.HOME) "订单与 CDK 工具" else "GitHub 账户与 ops 权限"
                        },
                    )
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
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                // Tab 内容区是整屏尺寸，切换时不做尺寸动画。
                motion.horizontalScreen(fromEnd = targetState.ordinal > initialState.ordinal)
            },
            label = "MainTabContent",
        ) { tab ->
            when (tab) {
                MainTab.HOME -> {
                    HomeScreen(
                        state = state,
                        contentPadding = innerPadding,
                        scrollBehavior = homeScrollBehavior,
                        listState = homeListState,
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
                }

                MainTab.MINE -> {
                    MineScreen(
                        state = state,
                        contentPadding = innerPadding,
                        scrollBehavior = mineScrollBehavior,
                        listState = mineListState,
                        onLoginClick = onLoginClick,
                        onLogoutClick = onLogoutClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedTabText(
    selectedTab: MainTab,
    motion: M3Motion,
    text: (MainTab) -> String,
) {
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            // 顶栏文案高度固定，用纯淡入淡出，避免顶栏每帧重排带动内容区抖动。
            motion.crossFade()
        },
        label = "TabText",
    ) { tab ->
        Text(text(tab))
    }
}
