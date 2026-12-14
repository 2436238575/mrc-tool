package com.mrctool.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mrctool.data.AppContainer
import com.mrctool.data.auth.AuthRepository
import com.mrctool.data.auth.AuthState
import com.mrctool.data.auth.AuthTokens
import com.mrctool.data.billing.BillingApi
import com.mrctool.data.billing.OrderInfo
import com.mrctool.data.net.ApiException
import com.mrctool.data.net.AuthExpiredException
import com.mrctool.data.ops.DownloadLogsData
import com.mrctool.data.ops.OpsApi
import com.mrctool.domain.QueryType
import com.mrctool.domain.QueryTypeDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class MainUiState(
    val auth: AuthState = AuthState.Checking,
    val input: String = "",
    val typeOverride: QueryType = QueryType.AUTO,
    val isQuerying: Boolean = false,
    val isFetchingLogs: Boolean = false,
    val isRecovering: Boolean = false,
    val order: OrderInfo? = null,
    val orderCdk: String? = null,
    val lastRecoveredCdk: String? = null,
    val logs: DownloadLogsData? = null,
    val logsError: String? = null,
    val queryError: String? = null,
    val typeDialogInput: String? = null,
    val showLogin: Boolean = false,
    val loginInProgress: Boolean = false,
    val loginError: String? = null,
    val showRecoverDialog: Boolean = false,
    val message: String? = null,
) {
    val resolvedType: QueryType? get() = QueryTypeDetector.resolve(input, typeOverride)

    val canRecover: Boolean
        get() {
            if (orderCdk.isNullOrBlank()) return false
            val current = auth
            return current is AuthState.LoggedIn && current.profile.canRecover()
        }
}

class MainViewModel(
    private val authRepository: AuthRepository,
    private val billingApi: BillingApi,
    private val opsApi: OpsApi,
) : ViewModel() {

    private val _ui = MutableStateFlow(MainUiState())
    val ui: StateFlow<MainUiState> = _ui.asStateFlow()

    private var logsJob: Job? = null
    private var pendingLogsCdk: String? = null

    init {
        viewModelScope.launch {
            authRepository.state.collect { authState ->
                val wasLoginVisible = _ui.value.showLogin
                _ui.update { current ->
                    current.copy(
                        auth = authState,
                        showLogin = if (authState is AuthState.LoggedIn) false else current.showLogin,
                        loginInProgress = if (authState is AuthState.LoggedIn) {
                            false
                        } else {
                            current.loginInProgress
                        },
                        loginError = if (authState is AuthState.LoggedIn) null else current.loginError,
                        message = if (authState is AuthState.LoggedIn && wasLoginVisible) {
                            "登录成功"
                        } else {
                            current.message
                        },
                    )
                }

                if (authState is AuthState.LoggedIn) {
                    val cdk = pendingLogsCdk
                    if (cdk != null && _ui.value.orderCdk == cdk) {
                        pendingLogsCdk = null
                        loadLogs(cdk)
                    }
                }
            }
        }

        viewModelScope.launch {
            try {
                authRepository.initialize()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendlyError(e)) }
            }
        }
    }

    fun onInputChange(value: String) {
        _ui.update {
            it.copy(
                input = value,
                queryError = null,
                typeDialogInput = null,
            )
        }
    }

    fun onTypeOverride(type: QueryType) {
        _ui.update { it.copy(typeOverride = type) }
    }

    fun query() {
        val state = _ui.value
        if (state.isQuerying) return
        val raw = state.input.trim()
        if (raw.isEmpty()) {
            _ui.update { it.copy(message = "请输入 CDK 或订单号") }
            return
        }
        val type = QueryTypeDetector.resolve(raw, state.typeOverride)
        if (type == null) {
            _ui.update { it.copy(typeDialogInput = raw) }
            return
        }
        performQuery(raw, type)
    }

    fun chooseQueryType(type: QueryType) {
        val raw = _ui.value.typeDialogInput ?: return
        _ui.update { it.copy(typeDialogInput = null) }
        performQuery(raw, type)
    }

    fun dismissTypeDialog() {
        _ui.update { it.copy(typeDialogInput = null) }
    }

    fun retryLogs() {
        val cdk = _ui.value.orderCdk ?: return
        requestLogs(cdk)
    }

    fun openLogin() {
        _ui.update { it.copy(showLogin = true, loginError = null) }
    }

    fun closeLogin() {
        _ui.update { it.copy(showLogin = false, loginInProgress = false, loginError = null) }
    }

    fun clearLoginError() {
        _ui.update { it.copy(loginError = null) }
    }

    fun onLoginFailed(message: String) {
        _ui.update { it.copy(loginInProgress = false, loginError = message) }
    }

    fun onTicketCaptured(ticket: String) {
        startLogin { authRepository.loginWithTicket(ticket) }
    }

    fun onTokensCaptured(accessToken: String, refreshToken: String) {
        startLogin { authRepository.loginWithTokens(AuthTokens(accessToken, refreshToken)) }
    }

    fun logoutLocal() {
        viewModelScope.launch {
            logsJob?.cancel()
            logsJob = null
            pendingLogsCdk = null
            authRepository.clearLocal()
            _ui.update {
                it.copy(
                    logs = null,
                    logsError = null,
                    isFetchingLogs = false,
                    lastRecoveredCdk = null,
                    message = "已清除本地登录态",
                )
            }
        }
    }

    fun requestRecover() {
        val state = _ui.value
        val cdk = state.orderCdk?.takeIf { it.isNotBlank() } ?: return
        if (state.isRecovering) return

        val auth = state.auth
        if (auth !is AuthState.LoggedIn) {
            pendingLogsCdk = cdk
            openLogin()
            return
        }
        if (!auth.profile.canRecover()) {
            _ui.update { it.copy(message = "当前账号没有重置下载限额的权限") }
            return
        }
        _ui.update { it.copy(showRecoverDialog = true) }
    }

    fun dismissRecoverDialog() {
        _ui.update { it.copy(showRecoverDialog = false) }
    }

    fun confirmRecover() {
        val cdk = _ui.value.orderCdk ?: return
        if (_ui.value.isRecovering) return
        _ui.update { it.copy(showRecoverDialog = false, isRecovering = true) }

        viewModelScope.launch {
            try {
                authRepository.withAccessToken { token ->
                    opsApi.recover(token, cdk)
                }
                _ui.update {
                    it.copy(
                        isRecovering = false,
                        lastRecoveredCdk = cdk,
                        message = "下载限额已重置",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthExpiredException) {
                pendingLogsCdk = cdk
                _ui.update { it.copy(isRecovering = false, message = "登录已过期，请重新登录") }
            } catch (e: Exception) {
                _ui.update { it.copy(isRecovering = false, message = friendlyError(e)) }
            }
        }
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }

    private fun performQuery(raw: String, type: QueryType) {
        if (type == QueryType.AUTO) return
        logsJob?.cancel()
        logsJob = null
        pendingLogsCdk = null

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isQuerying = true,
                    isFetchingLogs = false,
                    queryError = null,
                    logsError = null,
                    order = null,
                    orderCdk = null,
                    lastRecoveredCdk = null,
                    logs = null,
                )
            }
            try {
                val order = billingApi.query(type, raw)
                val cdk = order.cdk?.takeIf { it.isNotBlank() }
                    ?: throw ApiException(null, "订单响应缺少 CDK，无法查询下载记录")
                _ui.update {
                    it.copy(
                        isQuerying = false,
                        order = order,
                        orderCdk = cdk,
                    )
                }
                requestLogs(cdk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        isQuerying = false,
                        queryError = friendlyError(e),
                    )
                }
            }
        }
    }

    private fun requestLogs(cdk: String) {
        pendingLogsCdk = null
        if (_ui.value.auth !is AuthState.LoggedIn) {
            pendingLogsCdk = cdk
            _ui.update {
                it.copy(
                    logs = null,
                    logsError = null,
                    isFetchingLogs = false,
                )
            }
            return
        }
        loadLogs(cdk)
    }

    private fun loadLogs(cdk: String) {
        logsJob?.cancel()
        logsJob = viewModelScope.launch {
            _ui.update { it.copy(isFetchingLogs = true, logsError = null) }
            try {
                val data = authRepository.withAccessToken { token ->
                    opsApi.downloadLogs(token, cdk)
                }
                _ui.update { it.copy(isFetchingLogs = false, logs = data) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthExpiredException) {
                pendingLogsCdk = cdk
                _ui.update { it.copy(isFetchingLogs = false) }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        isFetchingLogs = false,
                        logsError = friendlyError(e),
                    )
                }
            }
        }
    }

    private fun startLogin(block: suspend () -> Unit) {
        if (_ui.value.loginInProgress) return
        viewModelScope.launch {
            _ui.update { it.copy(loginInProgress = true, loginError = null) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthExpiredException) {
                _ui.update {
                    it.copy(
                        loginInProgress = false,
                        loginError = e.message ?: "登录已失效，请重试",
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        loginInProgress = false,
                        loginError = friendlyError(e),
                    )
                }
            }
        }
    }

    private fun friendlyError(error: Throwable): String = when (error) {
        is ApiException -> error.message ?: "请求失败"
        is AuthExpiredException -> error.message ?: "登录已失效，请重新登录"
        is UnknownHostException -> "网络不可用，请检查网络连接"
        is SocketTimeoutException -> "请求超时，请稍后重试"
        is IOException -> "网络错误，请检查网络后重试"
        else -> error.message ?: "发生未知错误"
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(
                    authRepository = container.authRepository,
                    billingApi = container.billingApi,
                    opsApi = container.opsApi,
                )
            }
        }
    }
}
