package kg.fs.veylo.rss.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedStatus

@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["oauthSubject"], unique = true)
    ]
)
data class AccountEntity(
    @PrimaryKey val localAccountId: String,
    val oauthSubject: String?,
    val username: String?,
    val displayName: String,
    val avatarUrl: String?,
    val coverUrl: String?,
    val bio: String?,
    val website: String?,
    val profileUrl: String?,
    val locale: String?,
    val lastProfileSync: Long?,
    val guestAccount: Boolean
)

@Entity(tableName = "public_profiles")
data class PublicProfileEntity(
    @PrimaryKey val username: String,
    val displayName: String,
    val avatarPath: String?,
    val coverPath: String?,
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
    val growthBadgeUrl: String?,
    val namePerkJson: String?,
    val avatarEffectJson: String?,
    val badgesJson: String?,
    val managedBoardsJson: String?,
    val managedTopicsJson: String?,
    val publicStatsJson: String?,
    val followersMasked: Boolean,
    val lastFetchedAt: Long
)

@Entity(
    tableName = "subscriptions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["localAccountId"],
            childColumns = ["ownerAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["ownerAccountId", "username"], unique = true),
        Index(value = ["ownerAccountId"])
    ]
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val subscriptionId: Long = 0L,
    val ownerAccountId: String,
    val username: String,
    val rssUrl: String,
    val profileUrl: String,
    val createdAt: Long,
    val notificationsEnabled: Boolean,
    val initialSyncCompleted: Boolean,
    val lastSuccessfulSync: Long?,
    val lastSyncAttempt: Long?,
    val etag: String?,
    val lastModified: String?,
    val feedStatus: FeedStatus,
    val archived: Boolean
)

@Entity(
    tableName = "publications",
    indices = [
        Index(value = ["sourceUsername"]),
        Index(value = ["publishedAt"]),
        Index(value = ["firstDetectedAt"])
    ]
)
data class PublicationEntity(
    @PrimaryKey val publicationId: String,
    val canonicalUrl: String,
    val originalGuid: String?,
    val sourceUsername: String,
    val title: String,
    val summary: String,
    val sanitizedContent: String,
    val publishedAt: Long?,
    val dateValidity: DateValidity,
    val firstDetectedAt: Long,
    val lastUpdatedAt: Long,
    val categoriesJson: String,
    val mediaReferencesJson: String,
    val contentHash: String
)

@Entity(
    tableName = "account_publications",
    primaryKeys = ["ownerAccountId", "publicationId"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["localAccountId"],
            childColumns = ["ownerAccountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PublicationEntity::class,
            parentColumns = ["publicationId"],
            childColumns = ["publicationId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["subscriptionId"],
            childColumns = ["subscriptionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["publicationId"]),
        Index(value = ["subscriptionId"]),
        Index(value = ["ownerAccountId", "archivedStatus"])
    ]
)
data class AccountPublicationEntity(
    val ownerAccountId: String,
    val publicationId: String,
    val subscriptionId: Long,
    val readStatus: Boolean,
    val archivedStatus: Boolean,
    val firstImportedAt: Long
)

@Entity(
    tableName = "notification_history",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["localAccountId"],
            childColumns = ["ownerAccountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PublicationEntity::class,
            parentColumns = ["publicationId"],
            childColumns = ["publicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["ownerAccountId"]),
        Index(value = ["publicationId"]),
        Index(value = ["ownerAccountId", "publicationId"], unique = true)
    ]
)
data class NotificationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val notificationId: Long = 0L,
    val ownerAccountId: String,
    val publicationId: String,
    val detectedAt: Long,
    val deliveryState: String,
    val notificationReadStatus: Boolean
)

@Entity(
    tableName = "search_history",
    primaryKeys = ["ownerAccountId", "query"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["localAccountId"],
            childColumns = ["ownerAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["ownerAccountId", "lastUsedAt"])
    ]
)
data class SearchHistoryEntity(
    val ownerAccountId: String,
    val query: String,
    val lastUsedAt: Long
)
