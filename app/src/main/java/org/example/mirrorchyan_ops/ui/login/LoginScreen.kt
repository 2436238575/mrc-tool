@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package org.example.mirrorchyan_ops.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.google.gson.Gson
import org.example.mirrorchyan_ops.ui.common.rememberM3Motion
import org.example.mirrorchyan_ops.ui.main.MainUiState
import java.util.concurrent.atomic.AtomicBoolean

private const val LOGIN_URL =
    "https://ops.mirrorchyan.com/admin/api/v1/auth/github/login"

private const val JS_READ_TOKENS =
    "(function(){try{var a=localStorage.getItem('access_token')||'';" +
        "var r=localStorage.getItem('refresh_token')||'';return a+'|'+r;}catch(e){return '';}})()"

private const val JS_CLEAR_TOKENS =
    "(function(){try{localStorage.removeItem('access_token');" +
        "localStorage.removeItem('refresh_token');}catch(e){}return '';})()"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(
    state: MainUiState,
    onClose: () -> Unit,
    onTicketCaptured: (String) -> Unit,
    onTokensCaptured: (String, String) -> Unit,
    onLoginFailed: (String) -> Unit,
    onClearError: () -> Unit,
) {
    var progress by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val gson = remember { Gson() }
    val ticketGate = remember { TicketGate() }
    val fallbackGate = remember { AtomicBoolean(false) }

    val currentOnTicket by rememberUpdatedState(onTicketCaptured)
    val currentOnTokens by rememberUpdatedState(onTokensCaptured)
    val currentOnFailed by rememberUpdatedState(onLoginFailed)

    fun handleAuthUrl(url: String, view: WebView): Boolean {
        val uri = url.toUri()
        if (uri.host != "ops.mirrorchyan.com") return false
        if (uri.path != "/admin/login") return false

        val ticket = uri.getQueryParameter("ticket")
        if (!ticket.isNullOrBlank()) {
            if (ticketGate.tryConsume(ticket)) {
                view.stopLoading()
                currentOnTicket(ticket)
            }
            return true
        }

        val oauthError = uri.getQueryParameter("oauth_error")
        if (!oauthError.isNullOrBlank()) {
            view.stopLoading()
            currentOnFailed(oauthErrorMessage(oauthError))
            return true
        }
        return false
    }

    val webView = remember(context) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.userAgentString = settings.userAgentString
                .replace("; wv", "")
                .replace(" wv", "")

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress / 100f
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val url = request.url.toString()
                    if (handleAuthUrl(url, view)) return true
                    return request.url.scheme != "https"
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (url != null) handleAuthUrl(url, view)
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null) {
                        readFallbackTokens(view, url, gson, fallbackGate) { access, refresh ->
                            currentOnTokens(access, refresh)
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    super.onReceivedError(view, request, error)
                    if (request.isForMainFrame) {
                        currentOnFailed("登录页加载失败：${error.description}")
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: WebResourceResponse,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                        currentOnFailed("登录页返回 HTTP ${errorResponse.statusCode}")
                    }
                }
            }
        }
    }

    LaunchedEffect(webView) {
        webView.loadUrl(LOGIN_URL)
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    BackHandler(enabled = !state.loginInProgress) {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            onClose()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("登录 ops") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭登录")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            onClearError()
                            progress = 0f
                            webView.loadUrl(LOGIN_URL)
                        }
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "重新加载登录页")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = "将使用 GitHub 完成 ops 授权。登录凭据加密保存在本机。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }

            LoginWebPane(
                webView = webView,
                progress = progress,
                loginInProgress = state.loginInProgress,
                loginError = state.loginError,
                onRetry = {
                    onClearError()
                    progress = 0f
                    webView.loadUrl(LOGIN_URL)
                },
                onClose = onClose,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LoginWebPane(
    webView: WebView,
    progress: Float,
    loginInProgress: Boolean,
    loginError: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberM3Motion()

    Box(modifier = modifier) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = progress < 1f,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            enter = fadeIn(animationSpec = motion.defaultEffects),
            exit = fadeOut(animationSpec = motion.fastEffects),
        ) {
            LinearWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        AnimatedVisibility(
            visible = loginInProgress,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(animationSpec = motion.defaultEffects),
            exit = fadeOut(animationSpec = motion.fastEffects),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.animateEnterExit(
                        enter = scaleIn(
                            animationSpec = motion.defaultSpatial,
                            initialScale = 0.88f,
                        ),
                        exit = scaleOut(
                            animationSpec = motion.fastSpatial,
                            targetScale = 0.88f,
                        ),
                    ),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        LoadingIndicator(Modifier.size(48.dp))
                        Text(
                            "正在完成登录…",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "正在换取 ops 会话，请稍候。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = loginError,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            transitionSpec = {
                // 错误卡片出现/消失时高度会变，保留尺寸过渡，让底部卡片平滑长出。
                motion.contentTransform(
                    enter = slideInVertically(
                        animationSpec = motion.defaultSpatialOffset,
                        initialOffsetY = { height -> height / 2 },
                    ) + fadeIn(animationSpec = motion.defaultEffects),
                    exit = slideOutVertically(
                        animationSpec = motion.fastSpatialOffset,
                        targetOffsetY = { height -> height / 2 },
                    ) + fadeOut(animationSpec = motion.fastEffects),
                )
            },
            contentAlignment = Alignment.BottomCenter,
            contentKey = { it != null },
            label = "LoginError",
        ) { message ->
            if (message != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            Text("登录失败", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onRetry) {
                                Text("重试")
                            }
                            TextButton(onClick = onClose) {
                                Text("关闭")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readFallbackTokens(
    view: WebView,
    url: String,
    gson: Gson,
    gate: AtomicBoolean,
    onTokens: (String, String) -> Unit,
) {
    val uri = url.toUri()
    if (uri.host != "ops.mirrorchyan.com") return
    if (uri.path == "/admin/login") return
    if (!uri.path.orEmpty().startsWith("/admin")) return
    if (gate.get()) return

    view.evaluateJavascript(JS_READ_TOKENS) { raw ->
        val pair = parseTokenResult(raw, gson) ?: return@evaluateJavascript
        if (gate.compareAndSet(false, true)) {
            view.evaluateJavascript(JS_CLEAR_TOKENS, null)
            onTokens(pair.first, pair.second)
        }
    }
}

private fun parseTokenResult(raw: String?, gson: Gson): Pair<String, String>? {
    if (raw.isNullOrBlank() || raw == "null") return null
    val decoded = runCatching { gson.fromJson(raw, String::class.java) }.getOrNull() ?: return null
    val parts = decoded.split('|', limit = 2)
    if (parts.size != 2) return null
    val access = parts[0]
    val refresh = parts[1]
    if (access.isBlank() || refresh.isBlank()) return null
    return access to refresh
}

private fun oauthErrorMessage(code: String): String = when (code) {
    "pending" -> "账号已创建，等待管理员授权后即可登录。"
    "disabled" -> "该账号已被禁用。"
    "failed" -> "GitHub 登录失败，请重试。"
    else -> "登录失败：$code"
}

private class TicketGate {
    private var consumed: String? = null

    @Synchronized
    fun tryConsume(ticket: String): Boolean {
        if (consumed == ticket) return false
        consumed = ticket
        return true
    }
}
