package com.mrctool.data

import android.content.Context
import com.google.gson.Gson
import com.mrctool.BuildConfig
import com.mrctool.data.auth.AuthRepository
import com.mrctool.data.auth.KeystoreTokenStore
import com.mrctool.data.auth.WebViewCookieJar
import com.mrctool.data.auth.TokenStore
import com.mrctool.data.billing.BillingApi
import com.mrctool.data.net.HttpClientFactory
import com.mrctool.data.ops.OpsApi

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
