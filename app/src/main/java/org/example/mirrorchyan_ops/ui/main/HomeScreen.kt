@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package org.example.mirrorchyan_ops.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.mirrorchyan_ops.data.auth.AuthState
import org.example.mirrorchyan_ops.data.billing.OrderInfo
import org.example.mirrorchyan_ops.domain.QueryType
import org.example.mirrorchyan_ops.ui.common.ErrorCard
import org.example.mirrorchyan_ops.ui.common.M3Motion
import org.example.mirrorchyan_ops.ui.common.cardWidth
import org.example.mirrorchyan_ops.ui.common.copyToClipboard
import org.example.mirrorchyan_ops.ui.common.formatTime
import org.example.mirrorchyan_ops.ui.common.m3AnimateItem
import org.example.mirrorchyan_ops.ui.common.rememberM3Motion

@Composable
fun HomeScreen(
    state: MainUiState,
    contentPadding: PaddingValues,
    scrollBehavior: TopAppBarScrollBehavior,
    onInputChange: (String) -> Unit,
    onQuery: () -> Unit,
    onOpenDownloads: (String) -> Unit,
    onLoginClick: () -> Unit,
    onRecoverClick: () -> Unit,
    onDismissRecover: () -> Unit,
    onConfirmRecover: () -> Unit,
    onChooseType: (QueryType) -> Unit,
    onDismissTypeDialog: () -> Unit,
    onNotify: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    val motion = rememberM3Motion()
    val copyText: (String, String) -> Unit = { label, value ->
        copyToClipboard(context, label, value)
        onNotify("$label 已复制")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "query") {
            QueryCard(
                state = state,
                onInputChange = onInputChange,
                onQuery = onQuery,
                modifier = m3AnimateItem(motion),
            )
        }

        val queryError = state.queryError
        if (queryError != null) {
            item(key = "query-error") {
                ErrorCard(
                    message = queryError,
                    onRetry = onQuery,
                    modifier = m3AnimateItem(motion),
                )
            }
        }

        if (state.order == null && !state.isQuerying && queryError == null) {
            item(key = "empty") {
                EmptyHint(modifier = m3AnimateItem(motion))
            }
        }

        state.order?.let { order ->
            item(key = "order") {
                OrderCard(
                    order = order,
                    onCopy = copyText,
                    onOpenDownloads = onOpenDownloads,
                    modifier = m3AnimateItem(motion),
                )
            }
        }

        if (state.orderCdk != null) {
            item(key = "recover") {
                RecoverCard(
                    state = state,
                    onRecoverClick = onRecoverClick,
                    onLoginClick = onLoginClick,
                    modifier = m3AnimateItem(motion),
                )
            }
        }

        item(key = "bottom-spacer") { Spacer(Modifier.height(8.dp)) }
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
private fun QueryCard(
    state: MainUiState,
    onInputChange: (String) -> Unit,
    onQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberM3Motion()

    Card(
        modifier = modifier.cardWidth(),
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
                    AnimatedVisibility(
                        visible = state.input.isNotEmpty(),
                        enter = fadeIn(animationSpec = motion.defaultEffects) +
                            scaleIn(animationSpec = motion.defaultSpatial, initialScale = 0.8f),
                        exit = fadeOut(animationSpec = motion.fastEffects) +
                            scaleOut(animationSpec = motion.fastSpatial, targetScale = 0.8f),
                    ) {
                        IconButton(onClick = { onInputChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "清空输入")
                        }
                    }
                },
                supportingText = {
                    AnimatedContent(
                        targetState = inputHint(state),
                        // 提示文案固定单行，不做尺寸动画，避免输入框逐帧重排。
                        transitionSpec = { motion.crossFade() },
                        label = "InputHint",
                    ) { hint ->
                        if (hint != null) {
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onQuery() }),
            )

            Button(
                onClick = onQuery,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isQuerying && state.input.isNotBlank(),
            ) {
                AnimatedContent(
                    targetState = state.isQuerying,
                    // 按钮高度固定，只淡入淡出。
                    transitionSpec = { motion.crossFade() },
                    label = "QueryButton",
                ) { querying ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (querying) {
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
    }
}

@Composable
private fun OrderCard(
    order: OrderInfo,
    onCopy: (String, String) -> Unit,
    onOpenDownloads: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = order.plan
    val cdk = order.cdk
    val haptics = LocalHapticFeedback.current

    Card(
        modifier = modifier.cardWidth(),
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
                val copyCdk: () -> Unit = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopy("CDK", cdk)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(cdk) {
                            detectTapGestures(onLongPress = { copyCdk() })
                        }
                        .semantics {
                            onLongClick(label = "复制 CDK") {
                                copyCdk()
                                true
                            }
                        },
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
                    }
                }
//                Text(
//                    "长按 CDK 可复制",
//                    style = MaterialTheme.typography.bodySmall,
//                    color = MaterialTheme.colorScheme.onSurfaceVariant,
//                )

                FilledTonalButton(
                    onClick = { onOpenDownloads(cdk) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("查看下载记录")
                }
//                Text(
//                    "进入二级页面后查询该 CDK 的下载记录。",
//                    style = MaterialTheme.typography.bodySmall,
//                    color = MaterialTheme.colorScheme.onSurfaceVariant,
//                )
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
private fun RecoverCard(
    state: MainUiState,
    onRecoverClick: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auth = state.auth
    val motion = rememberM3Motion()
    val permissionBlocked = auth is AuthState.LoggedIn &&
        auth.profile.hasKnownPermissions &&
        !auth.profile.canRecover()
    val action = when {
        auth !is AuthState.LoggedIn -> RecoverAction.LOGIN
        permissionBlocked -> RecoverAction.BLOCKED
        else -> RecoverAction.READY
    }

    Card(
        modifier = modifier.cardWidth(),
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
                "重置下载限额",
                style = MaterialTheme.typography.bodyMedium,
            )

            AnimatedContent(
                targetState = action,
                transitionSpec = { motion.fadeThrough() },
                label = "RecoverAction",
            ) { current ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (current) {
                        RecoverAction.LOGIN -> {
                            Text(
                                "请先登录 ops，再执行重置。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(onClick = onLoginClick) {
                                Icon(Icons.Outlined.Login, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("登录")
                            }
                        }

                        RecoverAction.BLOCKED -> {
                            Text(
                                "当前账号没有 cdk:recover 权限，无法重置下载限额。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            FilledTonalButton(onClick = {}, enabled = false) {
                                Text("无重置权限")
                            }
                        }

                        RecoverAction.READY -> {
                            RecoverReadyContent(
                                state = state,
                                motion = motion,
                                onRecoverClick = onRecoverClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class RecoverAction { LOGIN, BLOCKED, READY }

@Composable
private fun RecoverReadyContent(
    state: MainUiState,
    motion: M3Motion,
    onRecoverClick: () -> Unit,
) {
    val recovered = state.lastRecoveredCdk != null && state.lastRecoveredCdk == state.orderCdk

    Column {
        AnimatedVisibility(
            visible = recovered,
            enter = expandVertically(
                animationSpec = motion.defaultSpatialSize,
                expandFrom = Alignment.Top,
            ) + fadeIn(animationSpec = motion.defaultEffects),
            exit = shrinkVertically(
                animationSpec = motion.defaultSpatialSize,
                shrinkTowards = Alignment.Top,
            ) + fadeOut(animationSpec = motion.fastEffects),
        ) {
            Row(
                modifier = Modifier.padding(bottom = 12.dp),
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
            text = "将重置 ${state.orderCdk} 的下载限额。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = onRecoverClick,
            enabled = !state.isRecovering && state.canRecover,
        ) {
            AnimatedContent(
                targetState = state.isRecovering,
                // 按钮高度固定，只淡入淡出。
                transitionSpec = { motion.crossFade() },
                label = "RecoverButton",
            ) { recovering ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (recovering) {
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
private fun EmptyHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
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
                    Text("订单号")
                }
                TextButton(onClick = { onChoose(QueryType.CDK) }) {
                    Text("CDK")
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
//                Text("该操作立即生效且不可撤销。")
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

private fun inputHint(state: MainUiState): String? {
    if (state.input.isBlank()) {
        return null
    }
    return when (state.detectedType) {
        QueryType.CDK -> "已识别为 CDK"
        QueryType.ORDER_ID -> "已识别为订单号"
        else -> "无法自动识别"
    }
}
