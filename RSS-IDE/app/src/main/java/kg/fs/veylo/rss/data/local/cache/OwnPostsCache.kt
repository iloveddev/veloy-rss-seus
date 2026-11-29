package kg.fs.veylo.rss.data.local.cache

import android.content.Context
import kg.fs.veylo.rss.data.local.database.RoomConverters
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.NamePerk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class CachedOwnPostsEnvelope(
    val username: String,
    val updatedAtMillis: Long,
    val posts: List<CachedOwnPostDto>
)

@Serializable
private data class CachedOwnPostDto(
    val publicationId: String,
    val canonicalUrl: String,
    val sourceUsername: String,
    val authorDisplayName: String,
    val authorAvatarUrl: String? = null,
    val authorNamePerk: NamePerk? = null,
    val authorGrowthLevel: Int? = null,
    val authorGrowthName: String? = null,
    val authorGrowthBadgeUrl: String? = null,
    val title: String,
    val summary: String,
    val blocksJson: String,
    val publishedAtMillis: Long? = null,
    val dateValidity: DateValidity = DateValidity.UNAVAILABLE,
    val firstDetectedAtMillis: Long,
    val categories: List<String> = emptyList(),
    val mediaUrls: List<String> = emptyList()
)

/**
 * Stores signed-in user's own S.EUS RSS publications per username in a dedicated local cache file,
 * completely isolated from feed subscriptions and unread counters.
 */
class OwnPostsCache(context: Context) {

    private val dir = File(context.applicationContext.cacheDir, "veylo_own_posts")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(username: String): List<FeedPublication> = withContext(Dispatchers.IO) {
        val file = safeFileFor(username) ?: return@withContext emptyList()
        if (!file.exists()) return@withContext emptyList()

        runCatching {
            val env = json.decodeFromString<CachedOwnPostsEnvelope>(file.readText(Charsets.UTF_8))
            env.posts.map { dto ->
                FeedPublication(
                    publicationId = dto.publicationId,
                    canonicalUrl = dto.canonicalUrl,
                    sourceUsername = dto.sourceUsername,
                    authorDisplayName = dto.authorDisplayName,
                    authorAvatarUrl = dto.authorAvatarUrl,
                    authorNamePerk = dto.authorNamePerk,
                    authorGrowthLevel = dto.authorGrowthLevel,
                    authorGrowthName = dto.authorGrowthName,
                    authorGrowthBadgeUrl = dto.authorGrowthBadgeUrl,
                    title = dto.title,
                    summary = dto.summary,
                    blocks = RoomConverters.deserializeBlocks(dto.blocksJson),
                    publishedAtMillis = dto.publishedAtMillis,
                    dateValidity = dto.dateValidity,
                    firstDetectedAtMillis = dto.firstDetectedAtMillis,
                    categories = dto.categories,
                    mediaUrls = dto.mediaUrls,
                    isRead = true,
                    isArchived = false
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun save(username: String, posts: List<FeedPublication>) = withContext(Dispatchers.IO) {
        val file = safeFileFor(username) ?: return@withContext
        runCatching {
            dir.mkdirs()
            val env = CachedOwnPostsEnvelope(
                username = username.trim().lowercase(),
                updatedAtMillis = System.currentTimeMillis(),
                posts = posts.map { pub ->
                    CachedOwnPostDto(
                        publicationId = pub.publicationId,
                        canonicalUrl = pub.canonicalUrl,
                        sourceUsername = pub.sourceUsername,
                        authorDisplayName = pub.authorDisplayName,
                        authorAvatarUrl = pub.authorAvatarUrl,
                        authorNamePerk = pub.authorNamePerk,
                        authorGrowthLevel = pub.authorGrowthLevel,
                        authorGrowthName = pub.authorGrowthName,
                        authorGrowthBadgeUrl = pub.authorGrowthBadgeUrl,
                        title = pub.title,
                        summary = pub.summary,
                        blocksJson = RoomConverters.serializeBlocks(pub.blocks),
                        publishedAtMillis = pub.publishedAtMillis,
                        dateValidity = pub.dateValidity,
                        firstDetectedAtMillis = pub.firstDetectedAtMillis,
                        categories = pub.categories,
                        mediaUrls = pub.mediaUrls
                    )
                }
            )
            file.writeText(json.encodeToString(env), Charsets.UTF_8)
        }
    }

    suspend fun clear(username: String) = withContext(Dispatchers.IO) {
        safeFileFor(username)?.delete()
    }

    private fun safeFileFor(username: String): File? {
        val clean = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        if (clean.isBlank() || clean == "." || clean == "..") return null
        val candidate = File(dir, "$clean.json").canonicalFile
        val root = dir.canonicalFile
        if (!candidate.path.startsWith(root.path + File.separator)) return null
        return candidate
    }
}
