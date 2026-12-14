package org.example.mirrorchyan_ops.data.ops

import com.google.gson.Gson
import org.example.mirrorchyan_ops.data.net.ApiException
import org.example.mirrorchyan_ops.data.net.TokenExpiredException
import org.example.mirrorchyan_ops.testutil.jsonResponse
import org.example.mirrorchyan_ops.testutil.logsJson
import org.example.mirrorchyan_ops.testutil.opsJson
import org.example.mirrorchyan_ops.testutil.tokensJson
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpsApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: OpsApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = OpsApi(
            client = OkHttpClient(),
            gson = Gson(),
            baseUrl = server.url("/admin/api/v1").toString(),
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `exchange posts ticket and parses tokens`() = runBlocking {
        server.enqueue(jsonResponse(200, tokensJson("access-synthetic", "refresh-synthetic")))

        val tokens = api.exchange("ticket-synthetic")

        assertEquals("access-synthetic", tokens.accessToken)
        assertEquals("refresh-synthetic", tokens.refreshToken)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/admin/api/v1/auth/github/exchange", request.url.encodedPath)
        assertTrue(request.body?.utf8().orEmpty().contains("ticket-synthetic"))
    }

    @Test
    fun `refresh posts refresh token`() = runBlocking {
        server.enqueue(jsonResponse(200, tokensJson("access-2", "refresh-2")))

        val tokens = api.refresh("refresh-old")

        assertEquals("access-2", tokens.accessToken)
        val request = server.takeRequest()
        assertEquals("/admin/api/v1/auth/refresh", request.url.encodedPath)
        assertTrue(request.body?.utf8().orEmpty().contains("refresh-old"))
    }

    @Test
    fun `me parses profile and sends bearer token`() = runBlocking {
        server.enqueue(
            jsonResponse(
                200,
                opsJson(
                    """
                    {
                      "id": 1,
                      "username": "tester",
                      "display_name": "测试用户",
                      "email": "tester@example.invalid",
                      "roles": ["ops"],
                      "permissions": ["cdk:read", "cdk:recover", "cdk:download_log:read"]
                    }
                    """.trimIndent()
                ),
            )
        )

        val profile = api.me("access-synthetic")

        assertEquals("tester", profile.username)
        assertEquals("测试用户", profile.displayName)
        assertTrue(profile.canRecover())

        val request = server.takeRequest()
        assertEquals("Bearer access-synthetic", request.headers["Authorization"])
    }

    @Test
    fun `download logs sends cdk and bearer token`() = runBlocking {
        server.enqueue(jsonResponse(200, logsJson()))

        val data = api.downloadLogs("access-synthetic", "SYNTHETIC_CDK")

        assertEquals(1, data.list.orEmpty().size)
        assertEquals(1, data.total)
        assertEquals(123456789L, data.list.orEmpty().first().filesize)
        assertEquals("203.0.113.10, 198.51.100.20", data.list.orEmpty().first().ip)

        val request = server.takeRequest()
        assertEquals("Bearer access-synthetic", request.headers["Authorization"])
        assertEquals("SYNTHETIC_CDK", request.url.queryParameter("cdk"))
    }

    @Test
    fun `recover uses empty post with encoded cdk`() = runBlocking {
        server.enqueue(jsonResponse(200, opsJson(null)))

        api.recover("access-synthetic", "a/b")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/admin/api/v1/cdk/a%2Fb/recover", request.url.encodedPath)
        assertEquals("Bearer access-synthetic", request.headers["Authorization"])
        assertEquals("https://ops.mirrorchyan.com", request.headers["Origin"])
        assertEquals(0, request.body?.size ?: 0)
    }

    @Test
    fun `business code 9001 maps to token expired even on http 200`() {
        server.enqueue(jsonResponse(200, opsJson(null, code = 9001, msg = "expired")))

        assertThrows(TokenExpiredException::class.java) {
            runBlocking { api.downloadLogs("access-synthetic", "SYNTHETIC_CDK") }
        }
    }

    @Test
    fun `http 401 maps to token expired`() {
        server.enqueue(jsonResponse(401, """{"msg":"unauthorized"}"""))

        assertThrows(TokenExpiredException::class.java) {
            runBlocking { api.downloadLogs("access-synthetic", "SYNTHETIC_CDK") }
        }
    }

    @Test
    fun `business error surfaces server message`() {
        server.enqueue(
            jsonResponse(403, opsJson(null, code = 403, msg = "no permission"))
        )

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.recover("access-synthetic", "SYNTHETIC_CDK") }
        }
        assertEquals("no permission", error.message)
        assertEquals(403, error.httpStatus)
    }

    @Test
    fun `missing tokens in exchange fails`() {
        server.enqueue(jsonResponse(200, opsJson("""{"access_token":""}""")))

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.exchange("ticket-synthetic") }
        }
        assertNotNull(error.message)
    }
}
