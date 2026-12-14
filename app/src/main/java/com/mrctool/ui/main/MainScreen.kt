@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.mrctool.ui.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mrctool.data.auth.AuthState
import com.mrctool.data.billing.OrderInfo
import com.mrctool.data.ops.DownloadLog
import com.mrctool.data.ops.DownloadLogsData
import com.mrctool.domain.QueryType
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MainScreen(
    state: MainUiState,
    onInputChange: (String) -> Unit,
    onTypeOverride: (QueryType) -> Unit,
    onQuery: () -> Unit,
    onRetryLogs: () -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onRecoverClick: () -> Unit,
    onDismissRecover: () -> Unit,
    onConfirmRecover: () -> Unit,
    onChooseType: (QueryType) -> Unit,
    onDismissTypeDialog: () -> Unit,
    onConsumeMessage: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val isLoggedIn = state.auth is AuthState.LoggedIn

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onConsumeMessage()
    }

    val copyText: (String, String) -> Unit = { label, value ->
        copyToClipboard(context, label, value)
        scope.launch { snackbarHostState.showSnackbar("$label 已复制") }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("MRC Tool") },
                subtitle = { Text("MirrorChyan 订单与 CDK 工具") },
                actions = {
                    IconButton(onClick = onLoginClick) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = if (isLoggedIn) "重新登录" else "登录 ops",
                        )
                    }
                    if (isLoggedIn) {
                        IconButton(onClick = onLogoutClick) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "清除本地登录态")
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                AuthCard(
                    state = state,
                    onLoginClick = onLoginClick,
                    onLogoutClick = onLogoutClick,
                )
            }

            item {
                QueryCard(
                    state = state,
                    onInputChange = onInputChange,
                    onTypeOverride = onTypeOverride,
                    onQuery = onQuery,
                )
            }

            val queryError = state.queryError
            if (queryError != null) {
                item {
                    ErrorCard(
                        title = "查询失败",
                        message = queryError,
                        onRetry = onQuery,
                    )
                }
            }

            if (state.order == null && !state.isQuerying && queryError == null) {
                item { EmptyHint() }
            }

            state.order?.let { order ->
                item { OrderCard(order = order, onCopy = copyText) }
            }

            if (state.order != null) {
                item {
                    LogsCard(
                        state = state,
                        onLoginClick = onLoginClick,
                        onRetryLogs = onRetryLogs,
                    )
                }
            }

            if (state.orderCdk != null) {
                item {
                    RecoverCard(
                        state = state,
                        onRecoverClick = onRecoverClick,
                        onLoginClick = onLoginClick,
                    )
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    state.typeDialogInput?.let { rawInput ->
        TypeChoiceDialog(
            rawInput = rawInput,
            onChoose = onChooseType,
            onDismiss = onDismissTypeDialog,
        )
    }

    if (state.showRecoverDialog) {
        RecoverConfirmDialog(
            cdk = state.orderCdk.orEmpty(),
            isRecovering = state.isRecovering,
            onConfirm = onConfirmRecover,
            onDismiss = onDismissRecover,
        )
    }
}

@Composable
private fun AuthCard(
    state: MainUiState,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val auth = state.auth
    val isError = auth is AuthState.Expired
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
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
                Surface(
                    shape = CircleShape,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (auth is AuthState.LoggedIn) {
                            Text(
                                text = avatarInitial(auth),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            Icon(
                                imageVector = if (isError) {
                                    Icons.Outlined.WarningAmber
                                } else {
                                    Icons.Outlined.Lock
                                },
                                contentDescription = null,
                                tint = if (isError) {
                                    MaterialTheme.colorScheme.onError
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }
                    }
                }

                Column(Modifier.weight(1f)) {
                    Text(
                        text = when (auth) {
                            is AuthState.LoggedIn ->
                                auth.profile.displayName ?: auth.profile.username ?: "已登录 ops"
                            is AuthState.Expired -> "ops 登录已过期"
                            AuthState.Checking -> "正在检查登录态"
                            AuthState.LoggedOut -> "未登录 ops"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = when (auth) {
                            is AuthState.LoggedIn ->
                                auth.profile.username?.let { "@$it" } ?: "会话已保存在本机"
                            is AuthState.Expired -> "重新登录后可继续查看下载记录"
                            AuthState.Checking -> "正在读取本地加密凭据"
                            AuthState.LoggedOut -> "登录后可查看下载记录、重置下载限额"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (auth is AuthState.LoggedIn) {
                    TextButton(onClick = onLogoutClick) {
                        Text("退出")
                    }
                }
            }

            when (auth) {
                AuthState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LoadingIndicator(Modifier.size(24.dp))
                        Text("正在恢复会话…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                is AuthState.LoggedIn -> {
                    Text(
                        text = permissionSummary(auth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(onClick = onLoginClick) {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("重新登录")
                    }
                }

                AuthState.LoggedOut -> {
                    Text(
                        "登录 ops 后可以查询该 CDK 的下载记录，并在权限允许时重置下载限额。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = onLoginClick) {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("使用 GitHub 登录")
                    }
                }

                is AuthState.Expired -> {
                    Text(auth.message, style = MaterialTheme.typography.bodyMedium)
                    FilledTonalButton(onClick = onLoginClick) {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("重新登录")
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryCard(
    state: MainUiState,
    onInputChange: (String) -> Unit,
    onTypeOverride: (QueryType) -> Unit,
    onQuery: () -> Unit,
) {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null)
                Text("查询", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
                value = state.input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("CDK 或订单号") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.input.isNotEmpty()) {
                        IconButton(onClick = { onInputChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "清空输入")
                        }
                    }
                },
                supportingText = {
                    Text(
                        text = inputHint(state),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onQuery() }),
            )

            ConnectedTypeSelector(
                selected = state.typeOverride,
                onSelect = onTypeOverride,
            )

            Button(
                onClick = onQuery,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isQuerying && state.input.isNotBlank(),
            ) {
                if (state.isQuerying) {
                    LoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = LocalContentColor.current,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("查询中")
                } else {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("查询")
                }
            }
        }
    }
}

@Composable
private fun ConnectedTypeSelector(
    selected: QueryType,
    onSelect: (QueryType) -> Unit,
) {
    val options = remember {
        listOf(
            QueryType.AUTO to "自动",
            QueryType.CDK to "CDK",
            QueryType.ORDER_ID to "订单号",
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, (type, label) ->
            ToggleButton(
                checked = selected == type,
                onCheckedChange = { onSelect(type) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(label, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun OrderCard(
    order: OrderInfo,
    onCopy: (String, String) -> Unit,
) {
    val plan = order.plan
    val cdk = order.cdk

    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = plan?.title ?: "订单信息",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "订单详情",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!cdk.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null)
                        Column(Modifier.weight(1f)) {
                            Text("CDK", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = cdk,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        IconButton(onClick = { onCopy("CDK", cdk) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "复制 CDK")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SectionTitle("订单")
            InfoCell("订单号", order.orderId, monospace = true)
            InfoCell("自定义订单号", order.customOrderId, monospace = true)
            InfoPairRow(
                left = { InfoCell("平台", order.platform) },
                right = { InfoCell("购买数量", order.buyCount?.toString()) },
            )
            InfoCell("用户 ID", order.userId, monospace = true)
            InfoPairRow(
                left = { InfoCell("创建时间", formatTime(order.createdAt)) },
                right = { InfoCell("到期时间", formatTime(order.expiredAt)) },
            )
            val transferred = order.transferred ?: 0
            if (transferred > 0) {
                InfoCell("转移次数", transferred.toString())
            }

            if (plan != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionTitle("套餐")
                InfoCell("套餐名称", plan.title)
                InfoPairRow(
                    left = { InfoCell("有效天数", plan.validDays?.let { "$it 天" }) },
                    right = { InfoCell("CDK 数量", plan.cdkNumber?.toString()) },
                )
                InfoCell("套餐分组", plan.group)
                InfoCell("应用范围", plan.applications)
                InfoCell("模块范围", plan.modules)
            }
        }
    }
}

@Composable
private fun LogsCard(
    state: MainUiState,
    onLoginClick: () -> Unit,
    onRetryLogs: () -> Unit,
) {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Text(
                    text = "下载记录",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                state.logs?.total?.let { total ->
                    Text(
                        text = "$total 条",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when {
                state.auth !is AuthState.LoggedIn -> {
                    Text(
                        "登录 ops 后才能查看该 CDK 的下载记录。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = onLoginClick) {
                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("登录并继续")
                    }
                }

                state.isFetchingLogs -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LoadingIndicator(Modifier.size(24.dp))
                        Text("正在加载下载记录…", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                state.logsError != null -> {
                    InlineError(
                        message = state.logsError,
                        onRetry = onRetryLogs,
                    )
                }

                state.logs != null -> {
                    LogsContent(state.logs)
                }

                else -> {
                    Text("暂无下载记录。", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun LogsContent(logs: DownloadLogsData) {
    val list = logs.list.orEmpty()
    val totalSize = list.sumOf { it.filesize ?: 0L }
    val pageText = if (logs.page != null && logs.pageSize != null) {
        "第 ${logs.page} 页 · 每页 ${logs.pageSize} 条"
    } else {
        "本页 ${list.size} 条"
    }

    Text(
        text = "$pageText · 合计 ${formatBytes(totalSize)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (list.isEmpty()) {
        Text("该 CDK 最近没有下载记录。", style = MaterialTheme.typography.bodyMedium)
        return
    }

    Column {
        list.forEachIndexed { index, log ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            DownloadLogRow(log)
        }
    }
}

@Composable
private fun DownloadLogRow(log: DownloadLog) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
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
            text = listOfNotNull(
                log.version?.takeIf { it.isNotBlank() },
                formatTime(log.createdAt),
            ).joinToString(" · ").ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "IP ${log.ip ?: "—"}",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!log.ua.isNullOrBlank()) {
            Text(
                text = log.ua,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecoverCard(
    state: MainUiState,
    onRecoverClick: () -> Unit,
    onLoginClick: () -> Unit,
) {
    val auth = state.auth
    val permissionBlocked = auth is AuthState.LoggedIn &&
        auth.profile.hasKnownPermissions &&
        !auth.profile.canRecover()

    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                Text("下载限额", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "如果该 CDK 的下载次数已达上限，可以重置下载限额。操作立即生效，且不可撤销。",
                style = MaterialTheme.typography.bodyMedium,
            )

            if (auth !is AuthState.LoggedIn) {
                Text(
                    "请先登录 ops，再执行重置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = onLoginClick) {
                    Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("登录")
                }
            } else if (permissionBlocked) {
                Text(
                    "当前账号没有 cdk:recover 权限，无法重置下载限额。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                FilledTonalButton(onClick = {}, enabled = false) {
                    Text("无重置权限")
                }
            } else {
                if (state.lastRecoveredCdk != null && state.lastRecoveredCdk == state.orderCdk) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "已重置该 CDK 的下载限额",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "将重置 CDK ${state.orderCdk} 的下载限额。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FilledTonalButton(
                    onClick = onRecoverClick,
                    enabled = !state.isRecovering && state.canRecover,
                ) {
                    if (state.isRecovering) {
                        LoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = LocalContentColor.current,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("重置中")
                    } else {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("重置下载限额")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint() {
    Column(
        modifier = Modifier
            .cardWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            "输入 CDK 或订单号开始查询",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "订单查询无需登录；下载记录与重置限额需要 ops 登录态。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorCard(
    title: String,
    message: String,
    onRetry: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium)
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("重试")
                }
            }
        }
    }
}

@Composable
private fun InlineError(
    message: String,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        TextButton(onClick = onRetry) {
            Text("重试")
        }
    }
}

@Composable
private fun TypeChoiceDialog(
    rawInput: String,
    onChoose: (QueryType) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
        title = { Text("选择查询类型") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("无法自动判断输入内容的类型，请选择一种查询方式。")
                Text(
                    text = rawInput,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onChoose(QueryType.ORDER_ID) }) {
                    Text("按订单号")
                }
                TextButton(onClick = { onChoose(QueryType.CDK) }) {
                    Text("按 CDK")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun RecoverConfirmDialog(
    cdk: String,
    isRecovering: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {
            if (!isRecovering) onDismiss()
        },
        icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null) },
        title = { Text("重置下载限额？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("将重置以下 CDK 的下载限额：")
                Text(
                    text = cdk,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                )
                Text("该操作立即生效且不可撤销。")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isRecovering,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text("确认重置")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isRecovering) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun InfoCell(
    label: String,
    value: String?,
    monospace: Boolean = false,
) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
        )
    }
}

@Composable
private fun InfoPairRow(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.weight(1f)) { right() }
    }
}

private fun Modifier.cardWidth(): Modifier = widthIn(max = 720.dp).fillMaxWidth()

private fun inputHint(state: MainUiState): String {
    if (state.input.isBlank()) {
        return "支持 24 位 CDK，或 WeN/ALN 开头的订单号"
    }
    if (state.typeOverride != QueryType.AUTO) {
        return "将按${typeLabel(state.typeOverride)}查询"
    }
    return when (state.resolvedType) {
        QueryType.CDK -> "已识别为 CDK"
        QueryType.ORDER_ID -> "已识别为订单号"
        else -> "无法自动识别，查询时会让你选择类型"
    }
}

private fun typeLabel(type: QueryType): String = when (type) {
    QueryType.CDK -> "CDK"
    QueryType.ORDER_ID -> "订单号"
    QueryType.AUTO -> "自动识别"
}

private fun avatarInitial(auth: AuthState.LoggedIn): String {
    val name = auth.profile.displayName ?: auth.profile.username
    return name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "O"
}

private fun permissionSummary(auth: AuthState.LoggedIn): String {
    val profile = auth.profile
    val roleText = profile.roles.joinToString(" / ").ifBlank { "ops" }
    val permissionText = when {
        !profile.hasKnownPermissions -> "权限待确认"
        profile.canRecover() -> "可重置下载限额"
        else -> "无重置下载限额权限"
    }
    return "角色 $roleText · $permissionText"
}

private fun formatTime(value: String?): String? = value
    ?.takeIf { it.isNotBlank() }
    ?.replace('T', ' ')

private fun formatBytes(value: Long?): String {
    if (value == null || value < 0) return "—"
    if (value < 1024) return "$value B"
    val units = listOf("KB", "MB", "GB", "TB")
    var size = value / 1024.0
    var index = 0
    while (size >= 1024 && index < units.lastIndex) {
        size /= 1024
        index++
    }
    return String.format(Locale.CHINA, "%.1f %s", size, units[index])
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, value))
}
