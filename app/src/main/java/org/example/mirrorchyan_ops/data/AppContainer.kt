package org.example.mirrorchyan_ops.data

import android.content.Context
import com.google.gson.Gson
import org.example.mirrorchyan_ops.BuildConfig
import org.example.mirrorchyan_ops.data.auth.AuthRepository
import org.example.mirrorchyan_ops.data.auth.KeystoreTokenStore
import org.example.mirrorchyan_ops.data.auth.WebViewCookieJar
import org.example.mirrorchyan_ops.data.auth.TokenStore
import org.example.mirrorchyan_ops.data.billing.BillingApi
import org.example.mirrorchyan_ops.data.net.HttpClientFactory
import org.example.mirrorchyan_ops.data.ops.OpsApi

class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val gson = Gson()
    private val cookieJar = WebViewCookieJar()

    private val httpClient = HttpClientFactory.create(
        cookieJar = cookieJar,
        userAgent = HttpClientFactory.webViewUserAgent(appContext),
        debug = BuildConfig.DEBUG,
    )

    val billingApi = BillingApi(httpClient, gson)
    val opsApi = OpsApi(httpClient, gson)
    val tokenStore: TokenStore = KeystoreTokenStore(appContext)

    val authRepository = AuthRepository(
        opsApi = opsApi,
        tokenStore = tokenStore,
        cookieFlusher = cookieJar,
    )
}
