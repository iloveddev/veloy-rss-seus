package kg.fs.veylo.rss.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.AccountPublicationEntity
import kg.fs.veylo.rss.data.local.entity.NotificationHistoryEntity
import kg.fs.veylo.rss.data.local.entity.PublicProfileEntity
import kg.fs.veylo.rss.data.local.entity.PublicationEntity
import kg.fs.veylo.rss.data.local.entity.SearchHistoryEntity
import kg.fs.veylo.rss.data.local.entity.SubscriptionEntity
import kg.fs.veylo.rss.domain.FeedStatus
import kotlinx.coroutines.flow.Flow

data class FeedRowTuple(
    @Embedded val publication: PublicationEntity,
    val readStatus: Boolean,
    val archivedStatus: Boolean,
    val firstImportedAt: Long,
    val authorDisplayName: String?,
    val authorAvatarUrl: String?,
    val authorNamePerkJson: String?,
    val authorGrowthLevel: Int?,
    val authorGrowthName: String?,
    val authorGrowthBadgeUrl: String?
)

data class SubscriptionRowTuple(
    @Embedded val subscription: SubscriptionEntity,
    val displayName: String?,
    val avatarUrl: String?,
    val cachedCount: Int
)

data class NotificationRowTuple(
    @Embedded val notification: NotificationHistoryEntity,
    val sourceUsername: String,
    val publicationTitle: String,
    val canonicalUrl: String,
    val authorDisplayName: String?,
    val authorAvatarUrl: String?
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE localAccountId = :accountId LIMIT 1")
    fun observeAccount(accountId: String): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE localAccountId = :accountId LIMIT 1")
    suspend fun getAccount(accountId: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE oauthSubject = :subject LIMIT 1")
    suspend fun getAccountBySubject(subject: String): AccountEntity?

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE localAccountId = :accountId")
    suspend fun deleteById(accountId: String)
}

@Dao
interface PublicProfileDao {
    @Query("SELECT * FROM public_profiles WHERE username = :username LIMIT 1")
    fun observeProfile(username: String): Flow<PublicProfileEntity?>

    @Query("SELECT * FROM public_profiles WHERE username = :username LIMIT 1")
    suspend fun getProfile(username: String): PublicProfileEntity?

    @Query("SELECT * FROM public_profiles WHERE username IN (:usernames)")
    suspend fun getProfiles(usernames: List<String>): List<PublicProfileEntity>

    @Upsert
    suspend fun upsert(profile: PublicProfileEntity)
}

@Dao
interface SubscriptionDao {
    @Query(
        """
        SELECT s.*, p.displayName AS displayName, p.avatarUrl AS avatarUrl,
        (SELECT COUNT(*) FROM account_publications ap WHERE ap.subscriptionId = s.subscriptionId) AS cachedCount
        FROM subscriptions s
        LEFT JOIN public_profiles p ON p.username = s.username
        WHERE s.ownerAccountId = :accountId
        ORDER BY s.archived ASC, s.createdAt DESC
        """
    )
    fun observeSubscriptionsWithMeta(accountId: String): Flow<List<SubscriptionRowTuple>>

    @Query("SELECT * FROM subscriptions WHERE ownerAccountId = :accountId AND archived = 0")
    suspend fun getActiveSubscriptions(accountId: String): List<SubscriptionEntity>

    @Query("SELECT username FROM subscriptions WHERE ownerAccountId = :accountId AND archived = 0")
    fun observeActiveUsernames(accountId: String): Flow<List<String>>

    @Query("SELECT * FROM subscriptions WHERE ownerAccountId = :accountId AND username = :username LIMIT 1")
    suspend fun getByAccountAndUsername(accountId: String, username: String): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions WHERE subscriptionId = :subscriptionId LIMIT 1")
    suspend fun getById(subscriptionId: Long): SubscriptionEntity?

    @Query("SELECT COUNT(*) FROM subscriptions WHERE ownerAccountId = :accountId AND archived = 0")
    fun observeActiveCount(accountId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM subscriptions WHERE ownerAccountId = :accountId AND archived = 0")
    suspend fun getActiveCount(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("UPDATE subscriptions SET notificationsEnabled = :enabled WHERE subscriptionId = :subscriptionId")
    suspend fun setNotificationsEnabled(subscriptionId: Long, enabled: Boolean)

    @Query(
        """
        UPDATE subscriptions
        SET lastSyncAttempt = :attemptAt,
            lastSuccessfulSync = COALESCE(:successAt, lastSuccessfulSync),
            etag = COALESCE(:etag, etag),
            lastModified = COALESCE(:lastModified, lastModified),
            feedStatus = :status,
            initialSyncCompleted = :initialCompleted
        WHERE subscriptionId = :subscriptionId
        """
    )
    suspend fun updateSyncMetadata(
        subscriptionId: Long,
        attemptAt: Long,
        successAt: Long?,
        etag: String?,
        lastModified: String?,
        status: FeedStatus,
        initialCompleted: Boolean
    )

    @Query("UPDATE subscriptions SET archived = 1, notificationsEnabled = 0, feedStatus = :status WHERE subscriptionId = :subscriptionId")
    suspend fun archiveSubscription(subscriptionId: Long, status: FeedStatus = FeedStatus.ARCHIVED)

    @Query("DELETE FROM subscriptions WHERE subscriptionId = :subscriptionId")
    suspend fun deleteById(subscriptionId: Long)

    @Query("DELETE FROM subscriptions WHERE ownerAccountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}

@Dao
interface PublicationDao {
    @Query("SELECT * FROM publications WHERE publicationId = :publicationId LIMIT 1")
    suspend fun getById(publicationId: String): PublicationEntity?

    @Upsert
    suspend fun upsert(publication: PublicationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountLink(link: AccountPublicationEntity)

    @Query(
        """
        SELECT pub.*,
               ap.readStatus AS readStatus,
               ap.archivedStatus AS archivedStatus,
               ap.firstImportedAt AS firstImportedAt,
               pp.displayName AS authorDisplayName,
               pp.avatarUrl AS authorAvatarUrl,
               pp.namePerkJson AS authorNamePerkJson,
               pp.growthLevel AS authorGrowthLevel,
               pp.growthName AS authorGrowthName,
               pp.growthBadgeUrl AS authorGrowthBadgeUrl
        FROM account_publications ap
        INNER JOIN publications pub ON pub.publicationId = ap.publicationId
        LEFT JOIN public_profiles pp ON pp.username = pub.sourceUsername
        WHERE ap.ownerAccountId = :accountId AND ap.archivedStatus = 0
        ORDER BY COALESCE(pub.publishedAt, pub.firstDetectedAt) DESC, pub.publicationId DESC
        """
    )
    fun observeActiveFeed(accountId: String): Flow<List<FeedRowTuple>>

    @Query(
        """
        SELECT pub.*,
               ap.readStatus AS readStatus,
               ap.archivedStatus AS archivedStatus,
               ap.firstImportedAt AS firstImportedAt,
               pp.displayName AS authorDisplayName,
               pp.avatarUrl AS authorAvatarUrl,
               pp.namePerkJson AS authorNamePerkJson,
               pp.growthLevel AS authorGrowthLevel,
               pp.growthName AS authorGrowthName,
               pp.growthBadgeUrl AS authorGrowthBadgeUrl
        FROM account_publications ap
        INNER JOIN publications pub ON pub.publicationId = ap.publicationId
        LEFT JOIN public_profiles pp ON pp.username = pub.sourceUsername
        WHERE ap.ownerAccountId = :accountId AND pub.sourceUsername = :username
        ORDER BY COALESCE(pub.publishedAt, pub.firstDetectedAt) DESC, pub.publicationId DESC
        """
    )
    fun observeUserCachedPublications(accountId: String, username: String): Flow<List<FeedRowTuple>>

    @Query(
        """
        SELECT pub.*,
               ap.readStatus AS readStatus,
               ap.archivedStatus AS archivedStatus,
               ap.firstImportedAt AS firstImportedAt,
               pp.displayName AS authorDisplayName,
               pp.avatarUrl AS authorAvatarUrl,
               pp.namePerkJson AS authorNamePerkJson,
               pp.growthLevel AS authorGrowthLevel,
               pp.growthName AS authorGrowthName,
               pp.growthBadgeUrl AS authorGrowthBadgeUrl
        FROM account_publications ap
        INNER JOIN publications pub ON pub.publicationId = ap.publicationId
        LEFT JOIN public_profiles pp ON pp.username = pub.sourceUsername
        WHERE ap.ownerAccountId = :accountId AND ap.publicationId = :publicationId
        LIMIT 1
        """
    )
    fun observePublicationDetail(accountId: String, publicationId: String): Flow<FeedRowTuple?>

    @Query("SELECT EXISTS(SELECT 1 FROM account_publications WHERE ownerAccountId = :accountId AND publicationId = :publicationId)")
    suspend fun hasAccountPublication(accountId: String, publicationId: String): Boolean

    @Query("UPDATE account_publications SET readStatus = :read WHERE ownerAccountId = :accountId AND publicationId = :publicationId")
    suspend fun setReadStatus(accountId: String, publicationId: String, read: Boolean)

    @Query("UPDATE account_publications SET archivedStatus = 1 WHERE subscriptionId = :subscriptionId")
    suspend fun archiveBySubscription(subscriptionId: Long)

    @Query("UPDATE account_publications SET archivedStatus = 0 WHERE subscriptionId = :subscriptionId")
    suspend fun unarchiveBySubscription(subscriptionId: Long)

    @Query("DELETE FROM account_publications WHERE subscriptionId = :subscriptionId")
    suspend fun deleteLinksBySubscription(subscriptionId: Long)

    @Query("DELETE FROM account_publications WHERE ownerAccountId = :accountId")
    suspend fun deleteAllLinksForAccount(accountId: String)

    @Query("DELETE FROM account_publications WHERE ownerAccountId = :accountId AND firstImportedAt < :cutoffMillis AND readStatus = 1")
    suspend fun pruneOldReadLinks(accountId: String, cutoffMillis: Long)

    @Query("SELECT COUNT(*) FROM account_publications WHERE ownerAccountId = :accountId")
    fun observeTotalCachedCount(accountId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM account_publications WHERE ownerAccountId = :accountId")
    suspend fun getTotalCachedCount(accountId: String): Int

    @Query("SELECT COUNT(*) FROM account_publications WHERE ownerAccountId = :accountId AND archivedStatus = 0 AND readStatus = 0")
    fun observeUnreadCount(accountId: String): Flow<Int>

    @Query(
        """
        DELETE FROM publications
        WHERE publicationId NOT IN (SELECT DISTINCT publicationId FROM account_publications)
        """
    )
    suspend fun deleteOrphanPublications()
}

@Dao
interface NotificationHistoryDao {
    @Query(
        """
        SELECT nh.*,
               pub.sourceUsername AS sourceUsername,
               pub.title AS publicationTitle,
               pub.canonicalUrl AS canonicalUrl,
               pp.displayName AS authorDisplayName,
               pp.avatarUrl AS authorAvatarUrl
        FROM notification_history nh
        INNER JOIN publications pub ON pub.publicationId = nh.publicationId
        LEFT JOIN public_profiles pp ON pp.username = pub.sourceUsername
        WHERE nh.ownerAccountId = :accountId
        ORDER BY nh.detectedAt DESC, nh.notificationId DESC
        """
    )
    fun observeHistory(accountId: String): Flow<List<NotificationRowTuple>>

    @Query("SELECT COUNT(*) FROM notification_history WHERE ownerAccountId = :accountId AND notificationReadStatus = 0")
    fun observeUnreadNotificationCount(accountId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: NotificationHistoryEntity): Long

    @Query("UPDATE notification_history SET notificationReadStatus = 1 WHERE notificationId = :notificationId")
    suspend fun markAsRead(notificationId: Long)

    @Query("UPDATE notification_history SET notificationReadStatus = 1 WHERE ownerAccountId = :accountId AND publicationId = :publicationId")
    suspend fun markAsReadByPublication(accountId: String, publicationId: String)

    @Query("UPDATE notification_history SET deliveryState = :state WHERE ownerAccountId = :accountId AND publicationId = :publicationId")
    suspend fun updateDeliveryState(accountId: String, publicationId: String, state: String)

    @Query("UPDATE notification_history SET notificationReadStatus = 1 WHERE ownerAccountId = :accountId")
    suspend fun markAllAsRead(accountId: String)

    @Query("DELETE FROM notification_history WHERE ownerAccountId = :accountId")
    suspend fun clearHistory(accountId: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history WHERE ownerAccountId = :accountId ORDER BY lastUsedAt DESC LIMIT 15")
    fun observeRecentSearches(accountId: String): Flow<List<SearchHistoryEntity>>

    @Upsert
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE ownerAccountId = :accountId AND query = :query")
    suspend fun deleteQuery(accountId: String, query: String)

    @Query("DELETE FROM search_history WHERE ownerAccountId = :accountId")
    suspend fun clearForAccount(accountId: String)
}
