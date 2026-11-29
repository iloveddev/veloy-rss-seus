package kg.fs.veylo.rss.data.remote.mcp

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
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
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        val clampedLimit = limit.coerceIn(1, MAX_LIMIT)
        val payload = McpToolCallRequest(
            id = requestIdGenerator.getAndIncrement(),
            params = McpToolCallParams(
                name = "search_users",
                arguments = McpSearchUsersArguments(q = trimmed, limit = clampedLimit)
            )
        )
        when (val raw = executeRpcRequest(json.encodeToString(payload))) {
            is AppResult.Failure -> raw
            is AppResult.Success -> parseTwoStageResponse(raw.value)
        }
    }

    suspend fun searchPublicPosts(
        rawQuery: String,
        limit: Int = MAX_LIMIT
    ): AppResult<List<McpPostDto>> = withContext(Dispatchers.IO) {
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        executeGenericTool(
            toolName = "search_public_posts",
            args = mapOf(
                "q" to JsonPrimitive(trimmed),
                "limit" to JsonPrimitive(limit.coerceIn(1, MAX_LIMIT))
            )
        ) { inner ->
            json.decodeFromString<McpPostsPayload>(inner).posts.filter { it.id.isNotBlank() }
        }
    }

    suspend fun searchTopics(
        rawQuery: String,
        limit: Int = MAX_LIMIT
    ): AppResult<List<McpTopicDto>> = withContext(Dispatchers.IO) {
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        executeGenericTool(
            toolName = "search_topics",
            args = mapOf(
                "q" to JsonPrimitive(trimmed),
                "limit" to JsonPrimitive(limit.coerceIn(1, MAX_LIMIT))
            )
        ) { inner ->
            json.decodeFromString<McpTopicsPayload>(inner).topics.filter { it.slug.isNotBlank() || it.name.isNotBlank() }
        }
    }

    suspend fun searchBoards(
        rawQuery: String,
        limit: Int = MAX_LIMIT
    ): AppResult<List<McpBoardDto>> = withContext(Dispatchers.IO) {
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        executeGenericTool(
            toolName = "search_boards",
            args = mapOf(
                "q" to JsonPrimitive(trimmed),
                "limit" to JsonPrimitive(limit.coerceIn(1, MAX_LIMIT))
            )
        ) { inner ->
            json.decodeFromString<McpBoardsPayload>(inner).boards.filter { it.slug.isNotBlank() || it.name.isNotBlank() }
        }
    }

    suspend fun searchComments(
        rawQuery: String,
        limit: Int = MAX_LIMIT
    ): AppResult<List<McpCommentDto>> = withContext(Dispatchers.IO) {
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        executeGenericTool(
            toolName = "search_comments",
            args = mapOf(
                "q" to JsonPrimitive(trimmed),
                "limit" to JsonPrimitive(limit.coerceIn(1, MAX_LIMIT))
            )
        ) { inner ->
            json.decodeFromString<McpCommentsPayload>(inner).comments.filter { it.postId.isNotBlank() }
        }
    }

    suspend fun searchEverything(
        rawQuery: String,
        perType: Int = 5
    ): AppResult<McpEverythingPayload> = withContext(Dispatchers.IO) {
        val trimmed = validateQuery(rawQuery) ?: return@withContext validationErrorFor(rawQuery)
        val payload = McpGenericToolCallRequest(
            id = requestIdGenerator.getAndIncrement(),
            params = McpGenericToolCallParams(
                name = "search_everything",
                arguments = mapOf(
                    "q" to JsonPrimitive(trimmed),
                    "perType" to JsonPrimitive(perType.coerceIn(1, 5))
                )
            )
        )
        when (val raw = executeRpcRequest(json.encodeToString(payload))) {
            is AppResult.Failure -> raw
            is AppResult.Success -> {
                when (val textResult = extractTextEntries(raw.value)) {
                    is AppResult.Failure -> textResult
                    is AppResult.Success -> {
                        val firstText = textResult.value.firstOrNull()
                            ?: return@withContext AppResult.Failure(AppError.InvalidMcpJson)
                        runCatching {
                            AppResult.Success(json.decodeFromString<McpEverythingPayload>(firstText))
                        }.getOrElse {
                            AppResult.Failure(AppError.InvalidMcpJson)
                        }
                    }
                }
            }
        }
    }

    private fun validateQuery(rawQuery: String): String? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_QUERY_LENGTH) return null
        return trimmed
    }

    private fun <T> validationErrorFor(rawQuery: String): AppResult<T> {
        val trimmed = rawQuery.trim()
        return if (trimmed.isEmpty()) {
            AppResult.Failure(AppError.EmptySearchQuery)
        } else {
            AppResult.Failure(AppError.QueryTooLong)
        }
    }

    private fun <T> executeGenericTool(
        toolName: String,
        args: Map<String, JsonPrimitive>,
        mapper: (String) -> List<T>
    ): AppResult<List<T>> {
        val payload = McpGenericToolCallRequest(
            id = requestIdGenerator.getAndIncrement(),
            params = McpGenericToolCallParams(
                name = toolName,
                arguments = args
            )
        )
        return when (val raw = executeRpcRequest(json.encodeToString(payload))) {
            is AppResult.Failure -> raw
            is AppResult.Success -> parseListEntries(raw.value, mapper)
        }
    }

    private fun executeRpcRequest(bodyString: String): AppResult<String> {
        val requestBody = bodyString.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(endpointUrl)
            .post(requestBody)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> AppResult.Success(response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES))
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

    private fun extractTextEntries(rawJson: String): AppResult<List<String>> {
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

        val textEntries = result.content.mapNotNull { entry ->
            if (entry.type.equals("text", ignoreCase = true) && !entry.text.isNullOrBlank()) {
                entry.text
            } else {
                null
            }
        }
        if (textEntries.isEmpty()) {
            return AppResult.Failure(AppError.InvalidMcpJson)
        }
        return AppResult.Success(textEntries)
    }

    private fun <T> parseListEntries(rawJson: String, mapper: (String) -> List<T>): AppResult<List<T>> {
        val textEntries = when (val res = extractTextEntries(rawJson)) {
            is AppResult.Failure -> return res
            is AppResult.Success -> res.value
        }

        val collected = mutableListOf<T>()
        for (innerText in textEntries) {
            val mapped = runCatching { mapper(innerText) }.getOrElse {
                return AppResult.Failure(AppError.InvalidMcpJson)
            }
            collected += mapped
        }
        return AppResult.Success(collected)
    }

    internal fun parseTwoStageResponse(rawJson: String): AppResult<List<McpUserDto>> {
        return parseListEntries(rawJson) { innerText ->
            json.decodeFromString<McpUsersPayload>(innerText)
                .users
                .filter { it.username.isNotBlank() }
        }
    }

    companion object {
        const val MAX_QUERY_LENGTH = 80
        const val DEFAULT_LIMIT = 5
        const val MAX_LIMIT = 10
    }
}
