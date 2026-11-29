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
data class McpGenericToolCallRequest(
    val jsonrpc: String = "2.0",
    val id: Long,
    val method: String = "tools/call",
    val params: McpGenericToolCallParams
)

@Serializable
data class McpGenericToolCallParams(
    val name: String,
    val arguments: Map<String, JsonElement>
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

@Serializable
data class McpPostsPayload(
    val posts: List<McpPostDto> = emptyList()
)

@Serializable
data class McpPostDto(
    val id: String = "",
    val title: String = "",
    val summary: String? = null,
    val author: String? = null,
    val publishedAt: String? = null
)

@Serializable
data class McpTopicsPayload(
    val topics: List<McpTopicDto> = emptyList()
)

@Serializable
data class McpTopicDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val description: String? = null
)

@Serializable
data class McpBoardsPayload(
    val boards: List<McpBoardDto> = emptyList()
)

@Serializable
data class McpBoardDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val description: String? = null
)

@Serializable
data class McpCommentsPayload(
    val comments: List<McpCommentDto> = emptyList()
)

@Serializable
data class McpCommentDto(
    val commentId: String = "",
    val postId: String = "",
    val excerpt: String = "",
    val authorUsername: String? = null,
    val createdAt: String? = null
)

@Serializable
data class McpEverythingPayload(
    val q: String = "",
    val posts: List<McpPostDto> = emptyList(),
    val topics: List<McpTopicDto> = emptyList(),
    val boards: List<McpBoardDto> = emptyList(),
    val users: List<McpUserDto> = emptyList(),
    val comments: List<McpCommentDto> = emptyList()
)
