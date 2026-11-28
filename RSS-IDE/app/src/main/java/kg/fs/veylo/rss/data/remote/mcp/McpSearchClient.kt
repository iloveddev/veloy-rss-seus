package kg.fs.veylo.rss.data.remote.mcp

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException

class McpSearchClient(
    private val client: OkHttpClient,
    private val endpointUrl: String = NetworkConfig.MCP_PUBLIC_ENDPOINT
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val requestIdGenerator = AtomicLong(1L)

    suspend fun searchUsers(
        rawQuery: String,
        limit: Int = DEFAULT_LIMIT
    ): AppResult<List<McpUserDto>> = withContext(Dispatchers.IO) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return@withContext AppResult.Failure(AppError.EmptySearchQuery)
        }
        if (trimmed.length > MAX_QUERY_LENGTH) {
            return@withContext AppResult.Failure(AppError.QueryTooLong)
        }

        val clampedLimit = limit.coerceIn(1, MAX_LIMIT)
        val payload = McpToolCallRequest(
            id = requestIdGenerator.getAndIncrement(),
            params = McpToolCallParams(
                name = "search_users",
                arguments = McpSearchUsersArguments(q = trimmed, limit = clampedLimit)
            )
        )

        val requestBody = json.encodeToString(payload)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(endpointUrl)
            .post(requestBody)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                        parseTwoStageResponse(raw)
                    }
                    403 -> AppResult.Failure(AppError.Forbidden)
                    404 -> AppResult.Failure(AppError.NotFound)
                    429 -> {
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()
                        AppResult.Failure(AppError.RateLimited(retryAfter))
                    }
                    in 500..599 -> AppResult.Failure(AppError.ServerError(response.code))
                    else -> AppResult.Failure(AppError.ServerError(response.code))
                }
            }
        } catch (_: UnknownHostException) {
            AppResult.Failure(AppError.DnsFailure)
        } catch (_: SSLException) {
            AppResult.Failure(AppError.TlsFailure)
        } catch (_: SocketTimeoutException) {
            AppResult.Failure(AppError.Timeout)
        } catch (e: IOException) {
            AppResult.Failure(AppError.Unknown(e.message))
        }
    }

    internal fun parseTwoStageResponse(rawJson: String): AppResult<List<McpUserDto>> {
        val outer = runCatching {
            json.decodeFromString<McpJsonRpcResponse>(rawJson)
        }.getOrElse {
            return AppResult.Failure(AppError.InvalidMcpJson)
        }

        outer.error?.let { rpcErr ->
            return AppResult.Failure(
                AppError.JsonRpcError(rpcErr.message ?: "JSON-RPC error (${rpcErr.code ?: -1})")
            )
        }

        val result = outer.result ?: return AppResult.Failure(AppError.InvalidMcpJson)
        if (result.isError == true) {
            val msg = result.content.firstOrNull { !it.text.isNullOrBlank() }?.text
                ?: "MCP tool reported an error"
            return AppResult.Failure(AppError.JsonRpcError(msg))
        }

        val textEntries = result.content.filter {
            it.type.equals("text", ignoreCase = true) && !it.text.isNullOrBlank()
        }
        if (textEntries.isEmpty()) {
            return AppResult.Failure(AppError.InvalidMcpJson)
        }

        val collected = mutableListOf<McpUserDto>()
        for (entry in textEntries) {
            val innerText = entry.text ?: continue
            val innerPayload = runCatching {
                json.decodeFromString<McpUsersPayload>(innerText)
            }.getOrElse {
                return AppResult.Failure(AppError.InvalidMcpJson)
            }
            collected += innerPayload.users.filter { it.username.isNotBlank() }
        }

        return AppResult.Success(collected)
    }

    companion object {
        const val MAX_QUERY_LENGTH = 80
        const val DEFAULT_LIMIT = 5
        const val MAX_LIMIT = 10
    }
}
