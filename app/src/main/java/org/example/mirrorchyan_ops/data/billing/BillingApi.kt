package org.example.mirrorchyan_ops.data.billing

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import org.example.mirrorchyan_ops.data.net.ApiException
import org.example.mirrorchyan_ops.domain.QueryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class BillingApi(
    private val client: OkHttpClient,
    private val gson: Gson,
    baseUrl: String = "https://mirrorchyan.com",
) {
    private val baseUrl = baseUrl.trimEnd('/')

    suspend fun query(type: QueryType, value: String): OrderInfo = withContext(Dispatchers.IO) {
        val paramName = type.paramName
            ?: throw IllegalArgumentException("AUTO 类型未解析")
        val url = "$baseUrl/api/billing/order/query".toHttpUrl().newBuilder()
            .addQueryParameter(paramName, value)
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Referer", "https://mirrorchyan.com/zh/projects")
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            val parsed = try {
                gson.fromJson(body, OrderQueryResponse::class.java)
            } catch (_: JsonSyntaxException) {
                null
            }

            if (!response.isSuccessful) {
                throw ApiException(
                    code = parsed?.code,
                    message = parsed?.msg?.takeIf { it.isNotBlank() }
                        ?: httpMessage(response.code),
                    httpStatus = response.code,
                )
            }
            if (parsed == null) {
                throw ApiException(null, "订单查询响应解析失败", response.code)
            }
            if (parsed.code != 0 || (parsed.ec != null && parsed.ec != 200)) {
                throw ApiException(
                    code = parsed.code ?: parsed.ec,
                    message = parsed.msg?.takeIf { it.isNotBlank() } ?: "订单查询失败",
                    httpStatus = response.code,
                )
            }
            parsed.data ?: throw ApiException(
                code = parsed.code,
                message = "订单查询未返回数据",
                httpStatus = response.code,
            )
        }
    }

    private fun httpMessage(code: Int): String = when (code) {
        400 -> "请求参数有误（HTTP 400）"
        403 -> "访问被拒绝（HTTP 403）"
        404 -> "订单或 CDK 不存在（HTTP 404）"
        429 -> "请求过于频繁，请稍后再试（HTTP 429）"
        in 500..599 -> "订单服务暂时不可用（HTTP $code）"
        else -> "订单查询失败（HTTP $code）"
    }
}
