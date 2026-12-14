package org.example.mirrorchyan_ops.data.auth

import com.google.gson.Gson
import org.example.mirrorchyan_ops.data.net.AuthExpiredException
import org.example.mirrorchyan_ops.data.ops.OpsApi
import org.example.mirrorchyan_ops.testutil.FakeTokenStore
import org.example.mirrorchyan_ops.testutil.TestJwt
import org.example.mirrorchyan_ops.testutil.jsonResponse
import org.example.mirrorchyan_ops.testutil.logsJson
import org.example.mirrorchyan_ops.testutil.opsJson
import org.example.mirrorchyan_ops.testutil.tokensJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AuthRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var opsApi: OpsApi
    private lateinit var store: FakeTokenStore
    private lateinit var repository: AuthRepository
    private val client = OkHttpClient()
    private val gson = Gson()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        opsApi = OpsApi(client, gson, server.url("/admin/api/v1").toString())
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `refreshes once and retries after 9001`() = runBlocking {
        val now = Instant.now().epochSecond
        val oldAccess = TestJwt.token(now + 3600, nonce = "old")
        val newAccess = TestJwt.token(now + 7200, nonce = "new")
        store = FakeTokenStore(
            tokens = AuthTokens(oldAccess, "refresh-old"),
            profile = UserProfile("tester", "Tester"),
        )
        repository = AuthRepository(opsApi, store, CookieFlusher { })

        val logsCount = AtomicInteger()
        val refreshCount = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.url.encodedPath
                return when {
                    path.endsWith("/download-logs") -> {
                        if (logsCount.getAndIncrement() == 0) {
                            jsonResponse(401, opsJson(null, 9001, "expired"))
                        } else {
                            jsonResponse(200, logsJson())
                        }
                    }

                    path.endsWith("/auth/refresh") -> {
                        refreshCount.incrementAndGet()
                        jsonResponse(200, tokensJson(newAccess, "refresh-new"))
                    }

                    else -> jsonResponse(404, "{}")
                }
            }
        }

        repository.initialize()
        val data = repository.withAccessToken { token ->
            opsApi.downloadLogs(token, "SYNTHETIC_CDK")
        }

        assertEquals(1, data.list.orEmpty().size)
        assertEquals(1, refreshCount.get())
        assertEquals(newAccess, store.tokens?.accessToken)
        assertEquals("refresh-new", store.tokens?.refreshToken)
        assertTrue(repository.state.value is AuthState.LoggedIn)
    }

    @Test
    fun `marks session expired when refresh is rejected`() = runBlocking {
        val now = Instant.now().epochSecond
        val access = TestJwt.token(now + 3600)
        store = FakeTokenStore(
            tokens = AuthTokens(access, "refresh-old"),
            profile = UserProfile("tester", "Tester"),
        )
        repository = AuthRepository(opsApi, store, CookieFlusher { })

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.url.encodedPath.endsWith("/download-logs") ->
                        jsonResponse(401, opsJson(null, 9001, "expired"))

                    request.url.encodedPath.endsWith("/auth/refresh") ->
                        jsonResponse(401, opsJson(null, 9001, "refresh expired"))

                    else -> jsonResponse(404, "{}")
                }
            }
        }

        repository.initialize()

        assertThrows(AuthExpiredException::class.java) {
            runBlocking {
                repository.withAccessToken { token ->
                    opsApi.downloadLogs(token, "SYNTHETIC_CDK")
                }
            }
        }
        assertTrue(repository.state.value is AuthState.Expired)
        assertEquals(null, store.tokens)
    }

    @Test
    fun `initializes by refreshing expired access token`() = runBlocking {
        val now = Instant.now().epochSecond
        val expired = TestJwt.token(now - 120, nonce = "expired")
        val fresh = TestJwt.token(now + 3600, nonce = "fresh")
        store = FakeTokenStore(
            tokens = AuthTokens(expired, "refresh-old"),
            profile = UserProfile("tester", "Tester"),
        )
        repository = AuthRepository(opsApi, store, CookieFlusher { })

        val refreshCount = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (request.url.encodedPath.endsWith("/auth/refresh")) {
                    refreshCount.incrementAndGet()
                    jsonResponse(200, tokensJson(fresh, "refresh-new"))
                } else {
                    jsonResponse(404, "{}")
                }
            }
        }

        repository.initialize()

        assertEquals(1, refreshCount.get())
        assertEquals(fresh, store.tokens?.accessToken)
        assertTrue(repository.state.value is AuthState.LoggedIn)
    }

    @Test
    fun `concurrent 9001 responses trigger a single refresh`() = runBlocking {
        val now = Instant.now().epochSecond
        val oldAccess = TestJwt.token(now + 3600, nonce = "old")
        store = FakeTokenStore(
            tokens = AuthTokens(oldAccess, "refresh-old"),
            profile = UserProfile("tester", "Tester"),
        )
        repository = AuthRepository(opsApi, store, CookieFlusher { })

        val logsRequests = AtomicInteger()
        val refreshCount = AtomicInteger()
        val bothInitialRequests = CountDownLatch(2)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.url.encodedPath
                return when {
                    path.endsWith("/download-logs") -> {
                        if (logsRequests.getAndIncrement() < 2) {
                            bothInitialRequests.countDown()
                            bothInitialRequests.await(2, TimeUnit.SECONDS)
                            jsonResponse(401, opsJson(null, 9001, "expired"))
                        } else {
                            jsonResponse(200, logsJson())
                        }
                    }

                    path.endsWith("/auth/refresh") -> {
                        val index = refreshCount.incrementAndGet()
                        Thread.sleep(50)
                        jsonResponse(
                            200,
                            tokensJson(TestJwt.token(now + 3600 + index, nonce = "new$index"), "refresh-new$index"),
                        )
                    }

                    else -> jsonResponse(404, "{}")
                }
            }
        }

        repository.initialize()
        val results = listOf(
            async(Dispatchers.Default) {
                repository.withAccessToken { token -> opsApi.downloadLogs(token, "CDK-A") }
            },
            async(Dispatchers.Default) {
                repository.withAccessToken { token -> opsApi.downloadLogs(token, "CDK-B") }
            },
        ).awaitAll()

        assertEquals(2, results.size)
        assertEquals(1, refreshCount.get())
        assertEquals("refresh-new1", store.tokens?.refreshToken)
    }
}
