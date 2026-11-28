package kg.fs.veylo.rss.data.remote.mcp

import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class McpSearchClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: McpSearchClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = McpSearchClient(
            client = OkHttpClient(),
            endpointUrl = server.url("/api/mcp-public").toString()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `valid search request parses nested JSON and sends no auth header`() = runTest {
        val body = """
            {
              "jsonrpc": "2.0",
              "id": 2,
              "result": {
                "content": [
                  {
                    "type": "text",
                    "text": "{\n  \"users\": [\n    {\n      \"username\": \"ilove\",\n      \"displayName\": \"Ilov\",\n      \"ghost\": false\n    }\n  ]\n}"
                  }
                ]
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val result = client.searchUsers("  ilove  ", limit = 5)
        assertTrue(result is AppResult.Success)
        val users = (result as AppResult.Success).value
        assertEquals(1, users.size)
        assertEquals("ilove", users[0].username)
        assertEquals("Ilov", users[0].displayName)
        assertEquals(false, users[0].ghost)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertNull(recorded.getHeader("Authorization"))
        val sentBody = recorded.body.readUtf8()
        assertTrue(sentBody.contains("\"q\":\"ilove\""))
        assertTrue(sentBody.contains("\"name\":\"search_users\""))
    }

    @Test
    fun `empty query and overlong query fail validation before network call`() = runTest {
        val empty = client.searchUsers("   ")
        assertTrue(empty is AppResult.Failure && empty.error == AppError.EmptySearchQuery)

        val tooLong = client.searchUsers("a".repeat(81))
        assertTrue(tooLong is AppResult.Failure && tooLong.error == AppError.QueryTooLong)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `empty users array succeeds cleanly`() = runTest {
        val body = """
            {"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"{\"users\":[]}"}]}}
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val result = client.searchUsers("nobody")
        assertTrue(result is AppResult.Success)
        assertTrue((result as AppResult.Success).value.isEmpty())
    }

    @Test
    fun `json rpc error object maps to JsonRpcError`() = runTest {
        val body = """{"jsonrpc":"2.0","id":1,"error":{"code":-32602,"message":"Invalid params"}}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val result = client.searchUsers("test")
        assertTrue(result is AppResult.Failure)
        assertTrue((result as AppResult.Failure).error is AppError.JsonRpcError)
    }

    @Test
    fun `invalid nested JSON maps to InvalidMcpJson`() = runTest {
        val body = """{"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"not-valid-json"}]}}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val result = client.searchUsers("test")
        assertTrue(result is AppResult.Failure)
        assertEquals(AppError.InvalidMcpJson, (result as AppResult.Failure).error)
    }

    @Test
    fun `http 429 rate limit parses Retry-After header`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "45"))

        val result = client.searchUsers("ilove")
        assertTrue(result is AppResult.Failure)
        val err = (result as AppResult.Failure).error as AppError.RateLimited
        assertEquals(45L, err.retryAfterSeconds)
    }
}
