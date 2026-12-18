@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package org.example.mirrorchyan_ops.ui.main

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import org.example.mirrorchyan_ops.BuildConfig
import org.example.mirrorchyan_ops.data.auth.AuthState
import org.example.mirrorchyan_ops.ui.common.cardWidth
import org.example.mirrorchyan_ops.ui.common.rememberM3Motion

@Composable
fun MineScreen(
    state: MainUiState,
    contentPadding: PaddingValues,
    scrollBehavior: TopAppBarScrollBehavior,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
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
        item {
            ProfileCard(
                auth = state.auth,
                onLoginClick = onLoginClick,
                onLogoutClick = onLogoutClick,
            )
        }

        item {
            AboutCard()
        }
    }
}

@Composable
private fun ProfileCard(
    auth: AuthState,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val motion = rememberM3Motion()

    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            AnimatedContent(
                targetState = auth,
                transitionSpec = { motion.fadeThrough() },
                contentKey = { it::class },
                label = "AuthState",
            ) { current ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (current) {
                        AuthState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                AvatarPlaceholder(showLock = false)
                                Column {
                                    Text("正在检查登录态", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "正在读取本机加密凭据",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            LoadingIndicator(Modifier.size(24.dp))
                        }

                        is AuthState.LoggedIn -> {
                            val profile = current.profile
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                GitHubAvatar(
                                    username = profile.username,
                                    displayName = profile.displayName,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = profile.displayName ?: profile.username ?: "已登录 ops",
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = profile.username?.let { "@$it" } ?: "ops 账号",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Text(
                                text = permissionSummary(current),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (profile.permissions.isNotEmpty()) {
                                Text(
                                    text = "权限： ${profile.permissions.joinToString("、")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = onLoginClick) {
                                    Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("重新登录")
                                }
                                TextButton(onClick = onLogoutClick) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("退出登录")
                                }
                            }
                        }

                        AuthState.LoggedOut -> {
                            LoginPrompt(
                                title = "未登录 ops",
                                description = "登录后可查看 CDK 下载记录，并在权限允许时重置下载限额。",
                                buttonText = "使用 GitHub 登录",
                                onLoginClick = onLoginClick,
                            )
                        }

                        is AuthState.Expired -> {
                            LoginPrompt(
                                title = "登录已过期",
                                description = current.message,
                                buttonText = "重新登录",
                                onLoginClick = onLoginClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginPrompt(
    title: String,
    description: String,
    buttonText: String,
    onLoginClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AvatarPlaceholder(showLock = true)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    FilledTonalButton(onClick = onLoginClick) {
        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(buttonText)
    }
}

@Composable
private fun GitHubAvatar(
    username: String?,
    displayName: String?,
) {
    val context = LocalContext.current
    val avatarUrl = remember(username) {
        username?.takeIf { it.isNotBlank() }
            ?.let { "https://github.com/${Uri.encode(it)}.png?size=256" }
    }
    val avatarRequest = remember(avatarUrl, context) {
        avatarUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build()
        }
    }
    val initial = (displayName ?: username)
        ?.trim()
        ?.firstOrNull()
        ?.uppercaseChar()
        ?.toString()
        ?: "M"

    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (avatarRequest != null) {
            AsyncImage(
                model = avatarRequest,
                contentDescription = "GitHub 头像",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun AvatarPlaceholder(showLock: Boolean) {
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (showLock) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LoadingIndicator(Modifier.size(32.dp))
        }
    }
}

@Composable
private fun AboutCard() {
    Card(
        modifier = Modifier.cardWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("关于", style = MaterialTheme.typography.titleMedium)
            InfoLine("应用", "MirrorChyan")
            InfoLine("版本", BuildConfig.VERSION_NAME)
            Text(
                "登录凭据使用 AndroidKeyStore 加密保存在本机",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
        )
    }
}

private fun permissionSummary(auth: AuthState.LoggedIn): String {
    val profile = auth.profile
    val roleText = profile.roles.joinToString(" / ").ifBlank { "ops" }

    return "角色: $roleText"
}
