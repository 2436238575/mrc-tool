package org.example.mirrorchyan_ops.data.auth

import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import java.util.Base64

/** 仅读取 JWT payload 的 exp / username，不做签名校验。 */
object JwtUtils {

    fun expiresAtEpochSeconds(token: String): Long? = runCatching {
        val payload = decodePayload(token) ?: return null
        payload.get("exp")?.takeIf { !it.isJsonNull }?.asLong
    }.getOrNull()

    fun username(token: String): String? = runCatching {
        val payload = decodePayload(token) ?: return null
        payload.get("username")?.takeIf { !it.isJsonNull }?.asString
    }.getOrNull()

    private fun decodePayload(token: String): com.google.gson.JsonObject? {
        val parts = token.split('.')
        if (parts.size < 2) return null
        val bytes = Base64.getUrlDecoder().decode(parts[1])
        val json = String(bytes, StandardCharsets.UTF_8)
        return JsonParser.parseString(json).takeIf { it.isJsonObject }?.asJsonObject
    }
}
