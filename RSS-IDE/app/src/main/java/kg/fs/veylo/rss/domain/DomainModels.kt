package kg.fs.veylo.rss.domain

import kotlinx.serialization.Serializable

enum class DateValidity {
    EXACT,
    APPROXIMATE,
    UNAVAILABLE
}

enum class FeedStatus {
    HEALTHY,
    UNAVAILABLE,
    ERROR,
    ARCHIVED
}

@Serializable
data class NamePerk(
    val slug: String = "",
    val color: String? = null,
    val style: String? = null
)

@Serializable
data class AvatarEffect(
    val slug: String = "",
    val color: String? = null,
    val style: String? = null
)

@Serializable
data class ProfileBadge(
    val name: String,
    val text: String? = null,
    val icon: String? = null,
    val style: String? = null
)

@Serializable
data class PublicStats(
    val posts: Int? = null,
    val followers: Int? = null,
    val following: Int? = null,
    val likesReceived: Int? = null,
    val followersMasked: Boolean = false
)

data class AccountProfile(
    val localAccountId: String,
    val oauthSubject: String?,
    val username: String?,
    val displayName: String,
    val avatarUrl: String?,
    val coverUrl: String?,
    val bio: String?,
    val website: String?,
    val profileUrl: String?,
    val locale: String?,
    val isGuest: Boolean
)

data class PublicProfile(
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val coverUrl: String?,
    val bio: String?,
    val website: String?,
    val github: String?,
    val accountType: String?,
    val staff: Boolean,
    val createdAt: String?,
    val growthId: String?,
    val growthLevel: Int?,
    val growthName: String?,
    val growthBadgePngUrl: String?,
    val namePerk: NamePerk?,
    val avatarEffect: AvatarEffect?,
    val badges: List<ProfileBadge>,
    val managedBoards: List<String>,
    val managedTopics: List<String>,
    val stats: PublicStats?,
    val lastFetchedAt: Long
)

data class ExploreUserResult(
    val username: String,
    val displayName: String,
    val isFederatedGhost: Boolean,
    val enrichedProfile: PublicProfile?,
    val isLocallyFollowing: Boolean,
    val isSubscribing: Boolean = false
)

data class SubscriptionItem(
    val subscriptionId: Long,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val rssUrl: String,
    val profileUrl: String,
    val notificationsEnabled: Boolean,
    val initialSyncCompleted: Boolean,
    val lastSuccessfulSync: Long?,
    val lastSyncAttempt: Long?,
    val feedStatus: FeedStatus,
    val archived: Boolean,
    val cachedPublicationCount: Int
)

data class FeedPublication(
    val publicationId: String,
    val canonicalUrl: String,
    val sourceUsername: String,
    val authorDisplayName: String,
    val authorAvatarUrl: String?,
    val authorNamePerk: NamePerk?,
    val authorGrowthLevel: Int?,
    val authorGrowthName: String?,
    val authorGrowthBadgeUrl: String?,
    val title: String,
    val summary: String,
    val blocks: List<ContentBlock>,
    val publishedAtMillis: Long?,
    val dateValidity: DateValidity,
    val firstDetectedAtMillis: Long,
    val categories: List<String>,
    val mediaUrls: List<String>,
    val isRead: Boolean,
    val isArchived: Boolean
)

data class NotificationItem(
    val notificationId: Long,
    val publicationId: String,
    val sourceUsername: String,
    val authorDisplayName: String,
    val authorAvatarUrl: String?,
    val publicationTitle: String,
    val canonicalUrl: String,
    val detectedAtMillis: Long,
    val isRead: Boolean
)
