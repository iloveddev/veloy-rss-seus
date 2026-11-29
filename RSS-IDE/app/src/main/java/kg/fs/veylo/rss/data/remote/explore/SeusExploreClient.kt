package kg.fs.veylo.rss.data.remote.explore

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.data.parser.MarkdownBlockParser
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.ExploreBoardItem
import kg.fs.veylo.rss.domain.ExplorePostItem
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.NamePerk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

@Serializable
private data class SeusFeedResponseDto(
    val items: List<SeusFeedEntryDto> = emptyList()
)

@Serializable
private data class SeusFeedEntryDto(
    val post: SeusFeedPostDto? = null,
    val author: SeusFeedAuthorDto? = null
)

@Serializable
private data class SeusTopicRefDto(
    val id: String = "",
    val slug: String = "",
    val name: String = ""
)

@Serializable
private data class SeusBoardRefDto(
    val id: String = "",
    val slug: String = "",
    val name: String = ""
)

@Serializable
private data class SeusFeedPostDto(
    val id: String = "",
    val publicId: String? = null,
    val type: String? = null,
    val title: String = "",
    val summary: String? = null,
    val content: String? = null,
    val coverPath: String? = null,
    val firstImagePath: String? = null,
    val visibility: String? = null,
    val publishedAt: String? = null,
    val views: Int = 0,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val repostCount: Int = 0,
    val topics: List<SeusTopicRefDto> = emptyList(),
    val board: SeusBoardRefDto? = null
)

@Serializable
private data class SeusFeedAuthorDto(
    val username: String = "",
    val displayName: String? = null,
    val avatarPath: String? = null,
    val staff: Boolean = false,
    val namePerk: NamePerk? = null
)

@Serializable
private data class SeusBoardsResponseDto(
    val items: List<SeusBoardItemDto> = emptyList()
)

@Serializable
private data class SeusBoardItemDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val description: String? = null,
    val icon: String? = null,
    val color: String? = null,
    val coverPath: String? = null,
    val postCount: Int = 0
)

@Serializable
private data class SeusPostDetailResponseDto(
    val id: String = "",
    val publicId: String? = null,
    val title: String = "",
    val summary: String? = null,
    val content: String? = null,
    val coverPath: String? = null,
    val sourceUrl: String? = null,
    val publishedAt: String? = null,
    val topicNames: List<String> = emptyList(),
    val topicRefs: List<SeusTopicRefDto> = emptyList(),
    val board: SeusBoardRefDto? = null,
    val author: SeusFeedAuthorDto? = null
)

class SeusExploreClient(
    private val client: OkHttpClient,
    private val feedEndpoint: String = NetworkConfig.EXPLORE_FEED_ENDPOINT,
    private val boardsEndpoint: String = NetworkConfig.EXPLORE_BOARDS_ENDPOINT,
    private val postDetailEndpointTemplate: String = NetworkConfig.POST_DETAIL_ENDPOINT_TEMPLATE
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun fetchPublicFeed(
        limit: Int = 25,
        offset: Int = 0
    ): AppResult<List<ExplorePostItem>> = withContext(Dispatchers.IO) {
        val url = "$feedEndpoint?limit=${limit.coerceIn(1, 50)}&offset=${offset.coerceAtLeast(0)}"
        when (val res = executeGet(url)) {
            is AppResult.Failure -> res
            is AppResult.Success -> {
                val parsed = runCatching {
                    json.decodeFromString<SeusFeedResponseDto>(res.value)
                }.getOrElse {
                    return@withContext AppResult.Failure(AppError.InvalidMcpJson)
                }

                val items = parsed.items.mapNotNull { entry ->
                    val post = entry.post ?: return@mapNotNull null
                    val author = entry.author ?: return@mapNotNull null
                    if (post.id.isBlank() || author.username.isBlank()) return@mapNotNull null

                    val postTitle = post.title.trim().ifEmpty {
                        post.summary?.trim()?.take(80) ?: post.content?.trim()?.take(80) ?: return@mapNotNull null
                    }
                    val snippet = post.summary?.trim()?.takeIf { it.isNotEmpty() }
                        ?: post.content?.trim()?.replace(Regex("\\s+"), " ")?.take(260)
                        ?: ""
                    val imageUrl = MediaUrlResolver.resolveMediaUrl(post.coverPath ?: post.firstImagePath)
                    val parsedDate = DateTimeUtils.parseRssOrIsoDate(post.publishedAt)

                    ExplorePostItem(
                        postId = post.id,
                        publicId = post.publicId,
                        title = postTitle,
                        summary = snippet,
                        contentPreview = post.content?.trim(),
                        imageUrl = imageUrl,
                        canonicalUrl = "${NetworkConfig.SEUS_ORIGIN}/post/${post.id}",
                        authorUsername = author.username,
                        authorDisplayName = author.displayName?.takeIf { it.isNotBlank() } ?: author.username,
                        authorAvatarUrl = MediaUrlResolver.resolveMediaUrl(author.avatarPath),
                        authorNamePerk = author.namePerk,
                        authorStaff = author.staff,
                        publishedAtMillis = parsedDate.epochMillis,
                        dateValidity = parsedDate.validity,
                        topics = post.topics.mapNotNull { it.name.takeIf { n -> n.isNotBlank() } },
                        boardName = post.board?.name?.takeIf { it.isNotBlank() },
                        boardSlug = post.board?.slug?.takeIf { it.isNotBlank() },
                        likeCount = post.likeCount,
                        commentCount = post.commentCount,
                        repostCount = post.repostCount,
                        views = post.views
                    )
                }
                AppResult.Success(items)
            }
        }
    }

    suspend fun fetchBoards(): AppResult<List<ExploreBoardItem>> = withContext(Dispatchers.IO) {
        when (val res = executeGet(boardsEndpoint)) {
            is AppResult.Failure -> res
            is AppResult.Success -> {
                val parsed = runCatching {
                    json.decodeFromString<SeusBoardsResponseDto>(res.value)
                }.getOrElse {
                    return@withContext AppResult.Failure(AppError.InvalidMcpJson)
                }

                val boards = parsed.items.mapNotNull { dto ->
                    if (dto.slug.isBlank() || dto.name.isBlank()) return@mapNotNull null
                    ExploreBoardItem(
                        id = dto.id.ifBlank { dto.slug },
                        slug = dto.slug,
                        name = dto.name,
                        description = dto.description?.trim(),
                        icon = dto.icon,
                        colorHex = dto.color,
                        coverUrl = MediaUrlResolver.resolveMediaUrl(dto.coverPath),
                        postCount = dto.postCount,
                        webUrl = "${NetworkConfig.SEUS_ORIGIN}/boards/${dto.slug}"
                    )
                }
                AppResult.Success(boards)
            }
        }
    }

    suspend fun fetchPostDetail(rawPostIdOrUrl: String): AppResult<FeedPublication> = withContext(Dispatchers.IO) {
        val cleanId = normalizePostId(rawPostIdOrUrl)
            ?: return@withContext AppResult.Failure(AppError.NotFound)

        val url = String.format(postDetailEndpointTemplate, cleanId)
        when (val res = executeGet(url)) {
            is AppResult.Failure -> res
            is AppResult.Success -> {
                val dto = runCatching {
                    json.decodeFromString<SeusPostDetailResponseDto>(res.value)
                }.getOrElse {
                    return@withContext AppResult.Failure(AppError.InvalidMcpJson)
                }
                if (dto.id.isBlank()) {
                    return@withContext AppResult.Failure(AppError.NotFound)
                }

                val canonicalUrl = "${NetworkConfig.SEUS_ORIGIN}/post/${dto.id}"
                val parsedDate = DateTimeUtils.parseRssOrIsoDate(dto.publishedAt)
                val coverUrl = MediaUrlResolver.resolveMediaUrl(dto.coverPath)
                val bodyText = dto.content?.takeIf { it.isNotBlank() } ?: dto.summary.orEmpty()
                val blocks = MarkdownBlockParser.parseToBlocks(
                    rawContent = bodyText,
                    coverImageUrl = coverUrl,
                    canonicalPostUrl = canonicalUrl
                )
                val authorUsername = dto.author?.username?.takeIf { it.isNotBlank() } ?: "s.eus"
                val authorDisplay = dto.author?.displayName?.takeIf { it.isNotBlank() } ?: authorUsername
                val categories = buildList {
                    dto.board?.name?.takeIf { it.isNotBlank() }?.let { add(it) }
                    addAll(dto.topicNames.filter { it.isNotBlank() })
                    if (dto.topicNames.isEmpty()) {
                        addAll(dto.topicRefs.mapNotNull { it.name.takeIf { n -> n.isNotBlank() } })
                    }
                }.distinct()

                val title = dto.title.trim().ifEmpty {
                    dto.summary?.trim()?.take(80) ?: canonicalUrl
                }
                val summary = dto.summary?.trim()?.takeIf { it.isNotEmpty() }
                    ?: bodyText.trim().replace(Regex("\\s+"), " ").take(240)

                val mediaUrls = blocks
                    .filterIsInstance<kg.fs.veylo.rss.domain.ContentBlock.ImageBlock>()
                    .map { it.url }
                    .distinct()

                AppResult.Success(
                    FeedPublication(
                        publicationId = canonicalUrl,
                        canonicalUrl = canonicalUrl,
                        sourceUsername = authorUsername,
                        authorDisplayName = authorDisplay,
                        authorAvatarUrl = MediaUrlResolver.resolveMediaUrl(dto.author?.avatarPath),
                        authorNamePerk = null,
                        authorGrowthLevel = null,
                        authorGrowthName = null,
                        authorGrowthBadgeUrl = null,
                        title = title,
                        summary = summary,
                        blocks = blocks,
                        publishedAtMillis = parsedDate.epochMillis,
                        dateValidity = if (parsedDate.epochMillis != null) parsedDate.validity else DateValidity.UNAVAILABLE,
                        firstDetectedAtMillis = System.currentTimeMillis(),
                        categories = categories,
                        mediaUrls = mediaUrls,
                        isRead = true,
                        isArchived = false
                    )
                )
            }
        }
    }

    private fun executeGet(url: String): AppResult<String> {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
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

    companion object {
        private val POST_ID_REGEX = Regex("^[a-zA-Z0-9_-]{2,64}$")

        fun normalizePostId(raw: String): String? {
            val trimmed = raw.trim()
            val extracted = when {
                trimmed.startsWith("${NetworkConfig.SEUS_ORIGIN}/post/", ignoreCase = true) ->
                    trimmed.substringAfter("/post/").substringBefore('?').substringBefore('#').trimEnd('/')
                trimmed.startsWith("https://", ignoreCase = true) -> return null
                else -> trimmed
            }
            return extracted.takeIf { POST_ID_REGEX.matches(it) }
        }
    }
}
