package org.example.mirrorchyan_ops.data.net

/** 服务端返回的非成功信封或 HTTP 错误。 */
open class ApiException(
    val code: Int?,
    message: String,
    val httpStatus: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/** ops 会话 access token 被服务端判定过期（业务码 9001 或 401/403）。 */
class TokenExpiredException(
    message: String = "登录已过期",
    val httpStatus: Int? = null,
) : Exception(message)

/** 刷新失败或本地无 token，需要重新走 GitHub 登录。 */
class AuthExpiredException(message: String = "登录已失效，请重新登录") : Exception(message)
