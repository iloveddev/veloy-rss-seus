package kg.fs.veylo.rss.data.remote.mcp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class McpToolCallRequest(
    val jsonrpc: String = "2.0",
    val id: Long,
    val method: String = "tools/call",
    val params: McpToolCallParams
)

@Serializable
data class McpToolCallParams(
    val name: String = "search_users",
    val arguments: McpSearchUsersArguments
)

@Serializable
data class McpSearchUsersArguments(
    val q: String,
    val limit: Int = 5
)

@Serializable
data class McpJsonRpcResponse(
    val jsonrpc: String? = null,
    val id: JsonElement? = null,
    val result: McpToolResult? = null,
    val error: McpJsonRpcError? = null
)

@Serializable
data class McpJsonRpcError(
    val code: Int? = null,
    val message: String? = null
)

@Serializable
data class McpToolResult(
    val content: List<McpContentEntry> = emptyList(),
    val isError: Boolean? = null
)

@Serializable
data class McpContentEntry(
    val type: String? = null,
    val text: String? = null
)

@Serializable
data class McpUsersPayload(
    val users: List<McpUserDto> = emptyList()
)

@Serializable
data class McpUserDto(
    val username: String = "",
    val displayName: String? = null,
    val ghost: Boolean = false
)
