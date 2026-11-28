package kg.fs.veylo.rss.data.remote.profile

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.domain.AvatarEffect
import kg.fs.veylo.rss.domain.NamePerk
import kg.fs.veylo.rss.domain.ProfileBadge
import kg.fs.veylo.rss.domain.PublicProfile
import kg.fs.veylo.rss.domain.PublicStats
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class UserCardDto(
    val growth: GrowthDto? = null,
    val username: String? = null,
    val displayName: String? = null,
    val avatarPath: String? = null,
    val coverPath: String? = null,
    val accountType: String? = null,
    val staff: Boolean? = null,
    val namePerk: NamePerkDto? = null,
    val avatarEffect: AvatarEffectDto? = null,
    val bio: String? = null,
    val github: String? = null,
    val website: String? = null,
    val createdAt: String? = null,
    // Intentionally never surfaced by default: lastLoginAt, following, isSelf, viewerSignedIn
    val badges: List<BadgeDto> = emptyList(),
    val managedBoards: List<JsonElement> = emptyList(),
    val managedTopics: List<JsonElement> = emptyList(),
    val stats: StatsDto? = null
)

@Serializable
data class GrowthDto(
    val id: String? = null,
    val level: Int? = null,
    val name: String? = null,
    val badge: GrowthBadgeDto? = null
)

@Serializable
data class GrowthBadgeDto(
    val svgUrl: String? = null,
    val pngUrl: String? = null,
    val motif: String? = null
)

@Serializable
data class NamePerkDto(
    val slug: String? = null,
    val color: String? = null,
    val style: String? = null
)

@Serializable
data class AvatarEffectDto(
    val slug: String? = null,
    val color: String? = null,
    val style: String? = null
)

@Serializable
data class BadgeDto(
    val name: String? = null,
    val text: String? = null,
    val icon: String? = null,
    val style: String? = null
)

@Serializable
data class StatsDto(
    val posts: Int? = null,
    val followers: Int? = null,
    val following: Int? = null,
    val likesReceived: Int? = null,
    val followersMasked: Boolean? = null
)

fun UserCardDto.toDomain(requestedUsername: String, fetchedAtMillis: Long): PublicProfile {
    val cleanUsername = username?.trim()?.takeIf { it.isNotEmpty() } ?: requestedUsername
    val cleanDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: cleanUsername

    // Prefer official PNG badge over SVG to avoid active SVG parsing concerns
    val badgePng = MediaUrlResolver.resolve(growth?.badge?.pngUrl)

    val mappedStats = stats?.let { s ->
        val masked = s.followersMasked == true
        PublicStats(
            posts = s.posts,
            followers = if (masked) null else s.followers,
            following = s.following,
            likesReceived = s.likesReceived,
            followersMasked = masked
        )
    }

    return PublicProfile(
        username = cleanUsername,
        displayName = cleanDisplay,
        avatarUrl = MediaUrlResolver.resolve(avatarPath),
        coverUrl = MediaUrlResolver.resolve(coverPath),
        bio = bio?.trim()?.takeIf { it.isNotEmpty() },
        website = MediaUrlResolver.resolveSeusWebUrl(website),
        github = github?.trim()?.takeIf { it.isNotEmpty() },
        accountType = accountType?.trim()?.takeIf { it.isNotEmpty() },
        staff = staff == true,
        createdAt = createdAt?.trim()?.takeIf { it.isNotEmpty() },
        growthId = growth?.id,
        growthLevel = growth?.level,
        growthName = growth?.name?.trim()?.takeIf { it.isNotEmpty() },
        growthBadgePngUrl = badgePng,
        namePerk = namePerk?.let {
            NamePerk(
                slug = it.slug.orEmpty(),
                color = it.color,
                style = it.style
            )
        },
        avatarEffect = avatarEffect?.let {
            AvatarEffect(
                slug = it.slug.orEmpty(),
                color = it.color,
                style = it.style
            )
        },
        badges = badges.mapNotNull { b ->
            val n = b.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            ProfileBadge(name = n, text = b.text, icon = b.icon, style = b.style)
        },
        managedBoards = extractLabelList(managedBoards),
        managedTopics = extractLabelList(managedTopics),
        stats = mappedStats,
        lastFetchedAt = fetchedAtMillis
    )
}

private fun extractLabelList(elements: List<JsonElement>): List<String> {
    return elements.mapNotNull { el ->
        when (el) {
            is JsonPrimitive -> el.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            is JsonObject -> {
                (el["name"] as? JsonPrimitive)?.contentOrNull
                    ?: (el["title"] as? JsonPrimitive)?.contentOrNull
                    ?: (el["slug"] as? JsonPrimitive)?.contentOrNull
            }
            else -> null
        }
    }
}
