package org.example.mirrorchyan_ops.data.auth

import org.example.mirrorchyan_ops.data.net.ApiException
import org.example.mirrorchyan_ops.data.net.AuthExpiredException
import org.example.mirrorchyan_ops.data.net.TokenExpiredException
import org.example.mirrorchyan_ops.data.ops.OpsApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface AuthState {
    data object Checking : AuthState
    data object LoggedOut : AuthState
    data class LoggedIn(
        val profile: UserProfile,
        val accessExpiresAtEpochSeconds: Long?,
    ) : AuthState

    data class Expired(val message: String) : AuthState
}

class AuthRepository(
    private val opsApi: OpsApi,
    private val tokenStore: TokenStore,
    private val cookieFlusher: CookieFlusher,
) {
    private val _state = MutableStateFlow<AuthState>(AuthState.Checking)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val initMutex = Mutex()
    private val refreshMutex = Mutex()

    @Volatile
    private var tokens: AuthTokens? = null

    @Volatile
    private var profile: UserProfile? = null

    private var initialized = false

    suspend fun initialize() {
        initMutex.withLock {
            if (initialized) return
            initialized = true

            val loaded = withContext(Dispatchers.IO) {
                tokenStore.loadTokens() to tokenStore.loadProfile()
            }
            tokens = loaded.first
            profile = loaded.second

            val current = tokens
            if (current == null) {
                _state.value = AuthState.LoggedOut
                return
            }

            if (needsRefresh(current.accessToken)) {
                try {
                    refreshTokens(current.accessToken)
                } catch (e: AuthExpiredException) {
                    _state.value = AuthState.Expired(e.message ?: "登录已失效，请重新登录")
                    return
                } catch (e: IOException) {
                    if (profile == null) {
                        _state.value = AuthState.Expired("网络异常，无法确认登录态，请重试")
                        return
                    }
                } catch (e: ApiException) {
                    if (profile == null) {
                        _state.value = AuthState.Expired(e.message ?: "服务异常，请稍后重试")
                        return
                    }
                }
            }

            val cachedProfile = profile
            if (cachedProfile != null) {
                _state.value = AuthState.LoggedIn(cachedProfile, accessExpiresAt())
                return
            }

            try {
                loadProfileFromServer()
            } catch (e: AuthExpiredException) {
                _state.value = AuthState.Expired(e.message ?: "登录已失效，请重新登录")
            } catch (_: Exception) {
                val minimal = UserProfile(username = tokens?.accessToken?.let(JwtUtils::username))
                profile = minimal
                _state.value = AuthState.LoggedIn(minimal, accessExpiresAt())
            }
        }
    }

    suspend fun loginWithTicket(ticket: String) {
        completeLogin(opsApi.exchange(ticket))
    }

    /** WebView 中 SPA 已自行完成 exchange 时，直接接收它写入 localStorage 的 token。 */
    suspend fun loginWithTokens(newTokens: AuthTokens) {
        completeLogin(newTokens)
    }

    private suspend fun completeLogin(newTokens: AuthTokens) {
        persistTokens(newTokens)
        cookieFlusher.flush()

        val me = try {
            opsApi.me(newTokens.accessToken)
        } catch (e: TokenExpiredException) {
            refreshTokens(newTokens.accessToken)
            opsApi.me(tokens?.accessToken ?: throw AuthExpiredException())
        } catch (e: AuthExpiredException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val resolvedProfile = me ?: UserProfile(
            username = JwtUtils.username(newTokens.accessToken),
        )
        profile = resolvedProfile
        withContext(Dispatchers.IO) { tokenStore.saveProfile(resolvedProfile) }
        initialized = true
        _state.value = AuthState.LoggedIn(resolvedProfile, accessExpiresAt())
    }

    /**
     * 所有需要 Bearer 的 ops 调用都从这里走：主动刷新 + 9001 时 single-flight 刷新并重试一次。
     */
    suspend fun <T> withAccessToken(block: suspend (String) -> T): T {
        val current = tokens ?: run {
            _state.value = AuthState.Expired("登录已失效，请重新登录")
            throw AuthExpiredException()
        }

        if (needsRefresh(current.accessToken)) {
            refreshTokens(current.accessToken)
        }

        val access = tokens?.accessToken ?: throw AuthExpiredException()
        return try {
            block(access)
        } catch (e: TokenExpiredException) {
            refreshTokens(access)
            val refreshed = tokens?.accessToken ?: throw AuthExpiredException()
            try {
                block(refreshed)
            } catch (second: TokenExpiredException) {
                markExpired(second.message ?: "登录已失效，请重新登录")
                throw AuthExpiredException(second.message ?: "登录已失效，请重新登录")
            }
        }
    }

    suspend fun clearLocal() {
        tokens = null
        profile = null
        withContext(Dispatchers.IO) { tokenStore.clear() }
        _state.value = AuthState.LoggedOut
    }

    fun currentProfile(): UserProfile? = profile

    private suspend fun loadProfileFromServer() {
        val current = tokens ?: throw AuthExpiredException()
        val me = try {
            opsApi.me(current.accessToken)
        } catch (e: TokenExpiredException) {
            refreshTokens(current.accessToken)
            opsApi.me(tokens?.accessToken ?: throw AuthExpiredException())
        }
        profile = me
        withContext(Dispatchers.IO) { tokenStore.saveProfile(me) }
        _state.value = AuthState.LoggedIn(me, accessExpiresAt())
    }

    /**
     * @param expectedAccess 调用方当时使用的 access token。等待锁期间若其他协程已完成刷新，
     * 这里会直接复用新 token，避免同一次失效触发多次 refresh 轮换。
     */
    private suspend fun refreshTokens(expectedAccess: String) {
        refreshMutex.withLock {
            val current = tokens ?: throw AuthExpiredException()
            if (current.accessToken != expectedAccess && !needsRefresh(current.accessToken)) {
                return
            }

            val refreshed = try {
                opsApi.refresh(current.refreshToken)
            } catch (e: TokenExpiredException) {
                markExpired(e.message ?: "登录已失效，请重新登录")
                throw AuthExpiredException(e.message ?: "登录已失效，请重新登录")
            } catch (e: ApiException) {
                if (isRefreshRejected(e)) {
                    markExpired(e.message ?: "登录已失效，请重新登录")
                    throw AuthExpiredException(e.message ?: "登录已失效，请重新登录")
                }
                throw e
            }

            persistTokens(refreshed)
            cookieFlusher.flush()
        }
    }

    private suspend fun persistTokens(newTokens: AuthTokens) {
        withContext(Dispatchers.IO) { tokenStore.saveTokens(newTokens) }
        tokens = newTokens
    }

    private suspend fun markExpired(message: String) {
        tokens = null
        withContext(Dispatchers.IO) { tokenStore.clear() }
        _state.value = AuthState.Expired(message)
    }

    private fun isRefreshRejected(error: ApiException): Boolean {
        val status = error.httpStatus ?: return false
        return status == 400 || status == 401 || status == 403 || error.code == 9001
    }

    private fun needsRefresh(accessToken: String): Boolean {
        val expiresAt = JwtUtils.expiresAtEpochSeconds(accessToken) ?: return true
        val now = System.currentTimeMillis() / 1000
        return expiresAt - now <= REFRESH_AHEAD_SECONDS
    }

    private fun accessExpiresAt(): Long? =
        tokens?.accessToken?.let(JwtUtils::expiresAtEpochSeconds)

    private companion object {
        const val REFRESH_AHEAD_SECONDS = 60L
    }
}
