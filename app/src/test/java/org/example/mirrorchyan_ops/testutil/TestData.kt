package org.example.mirrorchyan_ops.testutil

import org.example.mirrorchyan_ops.data.auth.AuthTokens
import org.example.mirrorchyan_ops.data.auth.TokenStore
import org.example.mirrorchyan_ops.data.auth.UserProfile
import mockwebserver3.MockResponse
import java.util.Base64

object TestJwt {
    fun token(
        expEpochSeconds: Long,
        username: String = "tester",
        nonce: String = "",
    ): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = encoder.encodeToString(
            """{"exp":$expEpochSeconds,"username":"$username","nonce":"$nonce"}""".toByteArray()
        )
        return "$header.$payload.sig"
    }
}

class FakeTokenStore(
    @Volatile var tokens: AuthTokens? = null,
    @Volatile var profile: UserProfile? = null,
) : TokenStore {
    @Synchronized
    override fun loadTokens(): AuthTokens? = tokens

    @Synchronized
    override fun saveTokens(tokens: AuthTokens) {
        this.tokens = tokens
    }

    @Synchronized
    override fun loadProfile(): UserProfile? = profile

    @Synchronized
    override fun saveProfile(profile: UserProfile) {
        this.profile = profile
    }

    @Synchronized
    override fun clear() {
        tokens = null
        profile = null
    }
}

fun jsonResponse(code: Int, body: String): MockResponse =
    MockResponse.Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

fun opsJson(data: String?, code: Int = 0, msg: String = "success"): String =
    if (data == null) {
        """{"code":$code,"msg":"$msg"}"""
    } else {
        """{"code":$code,"msg":"$msg","data":$data}"""
    }

fun tokensJson(access: String, refresh: String): String = opsJson(
    """{"access_token":"$access","refresh_token":"$refresh"}"""
)

fun logsJson(cdk: String = "SYNTHETIC_CDK"): String = opsJson(
    """
    {
      "list": [
        {
          "id": 1,
          "cdk": "$cdk",
          "resource": "synthetic-resource",
          "ip": "203.0.113.10, 198.51.100.20",
          "ua": "test-client",
          "filesize": 123456789,
          "version": "1.0.0",
          "created_at": "2026-01-02T03:04:05"
        }
      ],
      "total": 1,
      "page": 1,
      "page_size": 25
    }
    """.trimIndent()
)
