package org.example.mirrorchyan_ops.data.auth

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

fun interface CookieFlusher {
    fun flush()
}

/**
 * 让 OkHttp 与 WebView 共享 cookie：GitHub 登录态和阿里云 WAF cookie 都持久化在
 * CookieManager 中，原生请求复用；服务端下发的 cookie 也写回，供后续请求使用。
 */
class WebViewCookieJar : CookieJar, CookieFlusher {

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        return try {
            val header = CookieManager.getInstance().getCookie(url.toString()).orEmpty()
            if (header.isBlank()) {
                emptyList()
            } else {
                header.split(';').mapNotNull { part ->
                    Cookie.parse(url, part.trim())
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        try {
            val manager = CookieManager.getInstance()
            cookies.forEach { cookie -> manager.setCookie(url.toString(), cookie.toString()) }
            manager.flush()
        } catch (_: Throwable) {
            // CookieManager 不可用时不影响 Bearer 鉴权的请求。
        }
    }

    override fun flush() {
        runCatching { CookieManager.getInstance().flush() }
    }
}
