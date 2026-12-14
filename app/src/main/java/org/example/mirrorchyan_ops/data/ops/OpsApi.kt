package org.example.mirrorchyan_ops.data.ops

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import org.example.mirrorchyan_ops.data.auth.AuthTokens
import org.example.mirrorchyan_ops.data.auth.UserProfile
import org.example.mirrorchyan_ops.data.net.ApiException
import org.example.mirrorchyan_ops.data.net.TokenExpiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class OpsApi(
    private val client: OkHttpClient,
    private val gson: Gson,
    baseUrl: String = "https://ops.mirrorchyan.com/admin/api/v1",
) {
    private val baseUrl = baseUrl.trimEnd('/')

    suspend fun exchange(ticket: String): AuthTokens {
        val payload = gson.toJson(mapOf("ticket" to ticket))
        val request = newRequest("auth/github/exchange")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Referer", "https://ops.mirrorchyan.com/admin/login")
            .build()
        return parseTokenPair(execute(request))
    }

    suspend fun refresh(refreshToken: String): AuthTokens {
        val payload = gson.toJson(mapOf("refresh_token" to refreshToken))
        val request = newRequest("auth/refresh")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return parseTokenPair(execute(request))
    }

    suspend fun me(accessToken: String): UserProfile {
        val request = newRequest("auth/me")
            .get()
            .header("Authorization", "Bearer $accessToken")
            .header("Referer", "https://ops.mirrorchyan.com/admin/profile")
            .build()
        val data = dataOrThrow(execute(request))
        val info = try {
            gson.fromJson(data, MeInfo::class.java)
        } catch (_: JsonSyntaxException) {
            null
        } ?: throw ApiException(null, "用户信息解析失败")

        return UserProfile(
            username = info.username,
            displayName = info.displayName?.takeIf { it.isNotBlank() } ?: info.username,
            roles = info.roles.orEmpty(),
            permissions = info.permissions.orEmpty(),
        )
    }

    suspend fun downloadLogs(accessToken: String, cdk: String): DownloadLogsData {
        val url = "$baseUrl/download-logs".toHttpUrl().newBuilder()
            .addQueryParameter("cdk", cdk)
            .build()
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", "Bearer $accessToken")
            .header("Referer", "https://ops.mirrorchyan.com/admin/download-logs")
            .build()

        val data = dataOrThrow(execute(request))
        val parsed = try {
            gson.fromJson(data, DownloadLogsData::class.java)
        } catch (_: JsonSyntaxException) {
            null
        } ?: throw ApiException(null, "下载记录解析失败")

        return parsed.copy(list = parsed.list.orEmpty())
    }

    suspend fun recover(accessToken: String, cdk: String) {
        val url = "$baseUrl/cdk".toHttpUrl().newBuilder()
            .addPathSegment(cdk)
            .addPathSegment("recover")
            .build()
        val request = Request.Builder()
            .url(url)
            .post(ByteArray(0).toRequestBody(null))
            .header("Authorization", "Bearer $accessToken")
            .header("Origin", "https://ops.mirrorchyan.com")
            .header("Referer", "https://ops.mirrorchyan.com/admin/cdk")
            .build()
        checkSuccess(execute(request))
    }

    private fun newRequest(path: String): Request.Builder =
        Request.Builder().url("$baseUrl/$path".toHttpUrl())

    private suspend fun execute(request: Request): RawResponse = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            RawResponse(
                httpStatus = response.code,
                body = response.body.string(),
            )
        }
    }

    private fun parseTokenPair(raw: RawResponse): AuthTokens {
        val data = dataOrThrow(raw)
        val pair = try {
            gson.fromJson(data, TokenPair::class.java)
        } catch (_: JsonSyntaxException) {
            null
        }
        val access = pair?.accessToken
        val refresh = pair?.refreshToken
        if (access.isNullOrBlank() || refresh.isNullOrBlank()) {
            throw ApiException(null, "登录响应缺少 token", raw.httpStatus)
        }
        return AuthTokens(access, refresh)
    }

    private fun dataOrThrow(raw: RawResponse): JsonObject {
        val root = checkSuccess(raw)
        val data = root.get("data")
        if (data == null || data.isJsonNull || !data.isJsonObject) {
            throw ApiException(null, "响应缺少 data", raw.httpStatus)
        }
        return data.asJsonObject
    }

    private fun checkSuccess(raw: RawResponse): JsonObject {
        val root = try {
            JsonParser.parseString(raw.body).takeIf { it.isJsonObject }?.asJsonObject
        } catch (_: JsonSyntaxException) {
            null
        }
        val code = root?.get("code")?.takeIf { !it.isJsonNull }?.asInt
        val msg = root?.get("msg")?.takeIf { !it.isJsonNull }?.asString

        if (code == 9001) {
            throw TokenExpiredException(msg?.takeIf { it.isNotBlank() } ?: "登录已过期", raw.httpStatus)
        }
        if (raw.httpStatus == 401) {
            throw TokenExpiredException(msg?.takeIf { it.isNotBlank() } ?: "登录已过期", raw.httpStatus)
        }
        if (root == null) {
            throw ApiException(null, httpMessage(raw.httpStatus), raw.httpStatus)
        }
        if (raw.httpStatus !in 200..299) {
            throw ApiException(code, msg?.takeIf { it.isNotBlank() } ?: httpMessage(raw.httpStatus), raw.httpStatus)
        }
        if (code != 0) {
            throw ApiException(code, msg?.takeIf { it.isNotBlank() } ?: "请求失败", raw.httpStatus)
        }
        return root
    }

    private fun httpMessage(code: Int): String = when (code) {
        400 -> "请求参数有误（HTTP 400）"
        401 -> "登录已过期（HTTP 401）"
        403 -> "没有访问权限（HTTP 403）"
        404 -> "接口或数据不存在（HTTP 404）"
        429 -> "请求过于频繁，请稍后再试（HTTP 429）"
        in 500..599 -> "ops 服务暂时不可用（HTTP $code）"
        else -> "请求失败（HTTP $code）"
    }

    private data class RawResponse(val httpStatus: Int, val body: String)

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
