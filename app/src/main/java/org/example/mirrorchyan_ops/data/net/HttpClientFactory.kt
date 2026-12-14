package org.example.mirrorchyan_ops.data.net

import android.content.Context
import android.util.Log
import android.webkit.WebSettings
import okhttp3.CookieJar
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

object HttpClientFactory {

    fun webViewUserAgent(context: Context): String = runCatching {
        // 去掉 WebView 标记，避免 GitHub OAuth 把请求识别为内嵌浏览器。
        WebSettings.getDefaultUserAgent(context)
            .replace("; wv", "")
            .replace(" wv", "")
    }.getOrDefault(
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    )

    fun create(
        cookieJar: CookieJar,
        userAgent: String,
        debug: Boolean,
    ): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .addInterceptor(HeaderInterceptor(userAgent))
        .apply {
            if (debug) addInterceptor(SafeLogInterceptor())
        }
        .build()

    private class HeaderInterceptor(private val userAgent: String) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request().newBuilder()
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .build()
            return chain.proceed(request)
        }
    }

    /** 只记录 method/host/path，绝不记录 query（含 CDK、订单号）、头或响应体。 */
    private class SafeLogInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            Log.d("MrcHttp", "${request.method} ${request.url.host}${request.url.encodedPath}")
            return chain.proceed(request)
        }
    }
}
