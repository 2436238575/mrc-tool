package org.example.mirrorchyan_ops.data.billing

import com.google.gson.Gson
import org.example.mirrorchyan_ops.data.net.ApiException
import org.example.mirrorchyan_ops.domain.QueryType
import org.example.mirrorchyan_ops.testutil.jsonResponse
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BillingApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: BillingApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = BillingApi(
            client = OkHttpClient(),
            gson = Gson(),
            baseUrl = server.url("/").toString(),
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `queries by order id and parses order`() = runBlocking {
        server.enqueue(jsonResponse(200, ORDER_JSON))

        val order = api.query(QueryType.ORDER_ID, "WeN_SYNTHETIC_ORDER")

        assertEquals("WeN_SYNTHETIC_ORDER", order.orderId)
        assertEquals("SYNTHETIC_CDK", order.cdk)
        assertEquals("Synthetic Plan", order.plan?.title)
        assertEquals(30, order.plan?.validDays)
        assertEquals(123, order.buyCount)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/billing/order/query", request.url.encodedPath)
        assertEquals("WeN_SYNTHETIC_ORDER", request.url.queryParameter("order_id"))
        assertEquals(null, request.url.queryParameter("cdk"))
    }

    @Test
    fun `queries by cdk`() = runBlocking {
        server.enqueue(jsonResponse(200, ORDER_JSON))

        api.query(QueryType.CDK, "0123456789abcdef01234567")

        val request = server.takeRequest()
        assertEquals("0123456789abcdef01234567", request.url.queryParameter("cdk"))
        assertEquals(null, request.url.queryParameter("order_id"))
    }

    @Test
    fun `surfaces business error message`() {
        server.enqueue(
            jsonResponse(200, """{"ec":200,"code":40401,"msg":"订单不存在","data":null}""")
        )

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.query(QueryType.ORDER_ID, "missing") }
        }
        assertEquals("订单不存在", error.message)
        assertEquals(40401, error.code)
    }

    @Test
    fun `surfaces http error message`() {
        server.enqueue(
            jsonResponse(404, """{"code":404,"msg":"Cannot GET /api/billing/order/query"}""")
        )

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.query(QueryType.CDK, "missing") }
        }
        assertEquals("Cannot GET /api/billing/order/query", error.message)
        assertEquals(404, error.httpStatus)
    }

    @Test
    fun `fails when success envelope has no data`() {
        server.enqueue(jsonResponse(200, """{"ec":200,"code":0,"msg":"Success","data":null}"""))

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.query(QueryType.ORDER_ID, "empty") }
        }
        assertTrue(error.message.orEmpty().contains("未返回数据"))
    }

    private companion object {
        const val ORDER_JSON = """
        {
          "ec": 200,
          "code": 0,
          "msg": "Success",
          "data": {
            "platform": "synthetic",
            "order_id": "WeN_SYNTHETIC_ORDER",
            "custom_order_id": "CUSTOM-0001",
            "plan_id": "00000000-0000-0000-0000-000000000000",
            "buy_count": 123,
            "user_id": "user-1",
            "created_at": "2026-01-01T00:00:00",
            "expired_at": "2026-02-01T00:00:00",
            "transferred": 0,
            "cdk": "SYNTHETIC_CDK",
            "plan": {
              "title": "Synthetic Plan",
              "valid_days": 30,
              "group": "synthetic-group",
              "applications": "",
              "modules": "",
              "cdk_number": 1
            }
          }
        }
        """
    }
}
