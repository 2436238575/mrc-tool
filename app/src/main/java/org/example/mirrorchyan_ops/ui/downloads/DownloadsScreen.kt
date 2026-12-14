@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
package org.example.mirrorchyan_ops.ui.downloads

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.mirrorchyan_ops.data.auth.AuthState
import org.example.mirrorchyan_ops.data.ops.DownloadLog
import org.example.mirrorchyan_ops.ui.common.ErrorCard
import org.example.mirrorchyan_ops.ui.common.cardWidth
import org.example.mirrorchyan_ops.ui.common.formatBytes
import org.example.mirrorchyan_ops.ui.common.formatTime
import org.example.mirrorchyan_ops.ui.main.MainUiState

@Composable
fun DownloadsScreen(
    cdk: String,
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onLoginClick: () -> Unit,
    onRetry: () -> Unit,
    onToggleIp: () -> Unit,
    onLoad: (String) -> Unit,
) {
    val isLoggedIn = state.auth is AuthState.LoggedIn

    LaunchedEffect(cdk, isLoggedIn) {
        if (isLoggedIn) onLoad(cdk)
    }

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("下载记录")
                        Text(
                            text = cdk,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                state.auth is AuthState.Checking -> {
                    item {
                        LoadingCard("正在检查登录态…")
                    }
                }

                state.auth !is AuthState.LoggedIn -> {
                    item {
                        LoginRequiredCard(
                            auth = state.auth,
                            onLoginClick = onLoginClick,
                        )
                    }
                }

                state.isFetchingLogs || (state.logs == null && state.logsError == null) -> {
                    item {
                        LoadingCard("正在加载下载记录…")
                    }
                }

                state.logsError != null -> {
                    item {
                        ErrorCard(
                            message = state.logsError,
                            onRetry = onRetry,
                        )
                    }
                }

                state.logs != null -> {
                    val logs = state.logs.list.orEmpty()
//                    item {
//                        Text(
//                            text = "长按任意记录可隐藏或显示全部 IP 行",
//                            style = MaterialTheme.typography.bodySmall,
//                            color = MaterialTheme.colorScheme.onSurfaceVariant,
//                            modifier = Modifier.fillMaxWidth(),
//                        )
//                    }
                    if (logs.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.cardWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                            ) {
                                Text(
                                    "该 CDK 最近没有下载记录。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = logs,
                            key = { index, log -> log.id ?: index.toLong() },
                        ) { _, log ->
                            DownloadLogCard(
                                log = log,
                                ipHidden = state.ipsHidden,
                                onToggleIp = onToggleIp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingCard(text: String) {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LoadingIndicator(Modifier.size(28.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LoginRequiredCard(
    auth: AuthState,
    onLoginClick: () -> Unit,
) {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (auth is AuthState.Expired) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (auth is AuthState.Expired) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (auth is AuthState.Expired) "登录已过期" else "需要登录 ops",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (auth is AuthState.Expired) {
                            auth.message
                        } else {
                            "登录后才能查看该 CDK 的下载记录。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FilledTonalButton(onClick = onLoginClick) {
                Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (auth is AuthState.Expired) "重新登录" else "使用 GitHub 登录")
            }
        }
    }
}

@Composable
private fun DownloadLogCard(
    log: DownloadLog,
    ipHidden: Boolean,
    onToggleIp: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val toggleLabel = if (ipHidden) "显示全部 IP" else "隐藏全部 IP"

    Card(
        modifier = Modifier
            .cardWidth()
            .pointerInput(ipHidden) {
                detectTapGestures(
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleIp()
                    },
                )
            }
            .semantics {
                onLongClick(label = toggleLabel) {
                    onToggleIp()
                    true
                }
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = log.resource ?: "未知资源",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatBytes(log.filesize),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = "版本：${log.version?.takeIf { it.isNotBlank() } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "时间：${formatTime(log.createdAt) ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedVisibility(visible = !ipHidden) {
                Text(
                    text = "IP：${log.ip?.takeIf { it.isNotBlank() } ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "客户端：${log.ua?.takeIf { it.isNotBlank() } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
