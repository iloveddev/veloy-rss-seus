package kg.fs.veylo.rss.data.repository

import androidx.room.withTransaction
import kg.fs.veylo.rss.core.network.UrlValidator
import kg.fs.veylo.rss.core.security.LogRedactor
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.local.dao.AccountDao
import kg.fs.veylo.rss.data.local.dao.FeedRowTuple
import kg.fs.veylo.rss.data.local.dao.NotificationHistoryDao
import kg.fs.veylo.rss.data.local.dao.PublicationDao
import kg.fs.veylo.rss.data.local.dao.SubscriptionDao
import kg.fs.veylo.rss.data.local.database.RoomConverters
import kg.fs.veylo.rss.data.local.database.RssIdeDatabase
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.AccountPublicationEntity
import kg.fs.veylo.rss.data.local.entity.NotificationHistoryEntity
import kg.fs.veylo.rss.data.local.entity.PublicationEntity
import kg.fs.veylo.rss.data.local.entity.SubscriptionEntity
import kg.fs.veylo.rss.data.parser.ParsedRssChannel
import kg.fs.veylo.rss.data.parser.RssMalformedException
import kg.fs.veylo.rss.data.parser.RssParseSecurityException
import kg.fs.veylo.rss.data.parser.RssParser
import kg.fs.veylo.rss.data.remote.rss.RssClient
import kg.fs.veylo.rss.data.remote.rss.RssFetchOutcome
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.FeedStatus
import kg.fs.veylo.rss.domain.NotificationItem
import kg.fs.veylo.rss.domain.PublicProfile
import kg.fs.veylo.rss.domain.SubscriptionItem
import kg.fs.veylo.rss.notifications.PendingPostNotification
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

data class SyncRunSummary(
    val syncedSubscriptions: Int,
    val newPublicationsCount: Int,
    val notifiedCount: Int = 0,
    val lastError: AppError? = null
)

class FeedRepository(
    private val database: RssIdeDatabase,
    private val subscriptionDao: SubscriptionDao,
    private val publicationDao: PublicationDao,
    private val notificationHistoryDao: NotificationHistoryDao,
    private val rssClient: RssClient,
    private val profileRepository: ProfileRepository,
    private val settingsDataStore: SettingsDataStore,
    private val notificationManager: RssNotificationManager,
    private val accountDao: AccountDao = database.accountDao()
) {
    private val syncSemaphore = Semaphore(MAX_CONCURRENT_FEED_SYNC)
    private val perSubscriptionLocks = ConcurrentHashMap<Long, Mutex>()
    private val subscribeLocks = ConcurrentHashMap<String, Mutex>()

    fun observeActiveFeed(accountId: String): Flow<List<FeedPublication>> {
        return publicationDao.observeActiveFeed(accountId).map { rows -> rows.map { it.toDomain() } }
    }

    fun observeUserCachedPublications(accountId: String, username: String): Flow<List<FeedPublication>> {
        return publicationDao.observeUserCachedPublications(accountId, username.lowercase())
            .map { rows -> rows.map { it.toDomain() } }
    }

    fun observePublicationDetail(accountId: String, publicationId: String): Flow<FeedPublication?> {
        return publicationDao.observePublicationDetail(accountId, publicationId).map { it?.toDomain() }
    }

    fun observeSubscriptions(accountId: String): Flow<List<SubscriptionItem>> {
        return subscriptionDao.observeSubscriptionsWithMeta(accountId).map { tuples ->
            tuples.map { tuple ->
                SubscriptionItem(
                    subscriptionId = tuple.subscription.subscriptionId,
                    username = tuple.subscription.username,
                    displayName = tuple.displayName ?: tuple.subscription.username,
                    avatarUrl = tuple.avatarUrl,
                    rssUrl = tuple.subscription.rssUrl,
                    profileUrl = tuple.subscription.profileUrl,
                    notificationsEnabled = tuple.subscription.notificationsEnabled,
                    initialSyncCompleted = tuple.subscription.initialSyncCompleted,
                    lastSuccessfulSync = tuple.subscription.lastSuccessfulSync,
                    lastSyncAttempt = tuple.subscription.lastSyncAttempt,
                    feedStatus = tuple.subscription.feedStatus,
                    archived = tuple.subscription.archived,
                    cachedPublicationCount = tuple.cachedCount
                )
            }
        }
    }

    fun observeActiveSubscriptionUsernames(accountId: String): Flow<Set<String>> {
        return subscriptionDao.observeActiveUsernames(accountId).map { it.toSet() }
    }

    fun observeActiveSubscriptionCount(accountId: String): Flow<Int> =
        subscriptionDao.observeActiveCount(accountId)

    fun observeTotalCachedCount(accountId: String): Flow<Int> =
        publicationDao.observeTotalCachedCount(accountId)

    fun observeUnreadCount(accountId: String): Flow<Int> =
        publicationDao.observeUnreadCount(accountId)

    fun observeNotifications(accountId: String): Flow<List<NotificationItem>> {
        return notificationHistoryDao.observeHistory(accountId).map { rows ->
            rows.map { row ->
                NotificationItem(
                    notificationId = row.notification.notificationId,
                    publicationId = row.notification.publicationId,
                    sourceUsername = row.sourceUsername,
                    authorDisplayName = row.authorDisplayName ?: row.sourceUsername,
                    authorAvatarUrl = row.authorAvatarUrl,
                    publicationTitle = row.publicationTitle,
                    canonicalUrl = row.canonicalUrl,
                    detectedAtMillis = row.notification.detectedAt,
                    isRead = row.notification.notificationReadStatus
                )
            }
        }
    }

    fun observeUnreadNotificationCount(accountId: String): Flow<Int> =
        notificationHistoryDao.observeUnreadNotificationCount(accountId)

    /**
     * Fetches the public RSS feed for any S.EUS username without altering local subscriptions,
     * local stats, or unread feed counts. Used for viewing the signed-in user's own S.EUS posts.
     */
    suspend fun fetchPublicRssPreview(
        username: String,
        authorProfile: PublicProfile? = null
    ): AppResult<List<FeedPublication>> {
        val target = UrlValidator.fromUsername(username)
            ?: return AppResult.Failure(AppError.InvalidUsername)

        val fetchResult = rssClient.fetchFeed(target.rssUrl)
        val content = when (fetchResult) {
            is AppResult.Failure -> return fetchResult
            is AppResult.Success -> when (val outcome = fetchResult.value) {
                is RssFetchOutcome.Content -> outcome
                is RssFetchOutcome.NotModified -> return AppResult.Success(emptyList())
            }
        }

        val parsed = try {
            RssParser.parse(content.xml, target.username, RoomConverters::serializeBlocks)
        } catch (_: RssParseSecurityException) {
            return AppResult.Failure(AppError.InvalidRss)
        } catch (_: RssMalformedException) {
            return AppResult.Failure(AppError.MalformedXml)
        } catch (_: Exception) {
            return AppResult.Failure(AppError.MalformedXml)
        }

        val now = System.currentTimeMillis()
        val displayName = authorProfile?.displayName ?: parsed.displayName
        val avatarUrl = authorProfile?.avatarUrl ?: parsed.imageUrl

        val pubs = parsed.items.map { item ->
            FeedPublication(
                publicationId = item.publicationId,
                canonicalUrl = item.canonicalUrl,
                sourceUsername = target.username,
                authorDisplayName = displayName,
                authorAvatarUrl = avatarUrl,
                authorNamePerk = authorProfile?.namePerk,
                authorGrowthLevel = authorProfile?.growthLevel,
                authorGrowthName = authorProfile?.growthName,
                authorGrowthBadgeUrl = authorProfile?.growthBadgePngUrl,
                title = item.title,
                summary = item.sanitizedSummary,
                blocks = RoomConverters.deserializeBlocks(item.sanitizedBlocksJson),
                publishedAtMillis = item.publishedAtMillis,
                dateValidity = item.dateValidity,
                firstDetectedAtMillis = now,
                categories = item.categories,
                mediaUrls = item.mediaReferences,
                isRead = true,
                isArchived = false
            )
        }
        return AppResult.Success(pubs)
    }

    /**
     * Validates the individual RSS feed before creating a local subscription,
     * imports historical posts silently without notifications, and establishes sync baseline.
     */
    suspend fun subscribe(accountId: String, rawInput: String): AppResult<SubscriptionItem> {
        val safeAccountId = accountId.ifBlank { SettingsDataStore.GUEST_ACCOUNT_ID }
        val target = UrlValidator.normalizeSubscriptionInput(rawInput)
            ?: return AppResult.Failure(AppError.InvalidUsername)

        val lockKey = "$safeAccountId::${target.username}"
        val mutex = subscribeLocks.computeIfAbsent(lockKey) { Mutex() }

        return mutex.withLock {
            try {
                val existing = subscriptionDao.getByAccountAndUsername(safeAccountId, target.username)
                if (existing != null && !existing.archived) {
                    return@withLock AppResult.Failure(AppError.Unknown("ALREADY_SUBSCRIBED:${target.username}"))
                }

                // Validate that the RSS endpoint responds with a valid RSS 2.0 XML document
                val fetchResult = rssClient.fetchFeed(target.rssUrl)
                val content = when (fetchResult) {
                    is AppResult.Failure -> return@withLock fetchResult
                    is AppResult.Success -> when (val outcome = fetchResult.value) {
                        is RssFetchOutcome.Content -> outcome
                        is RssFetchOutcome.NotModified -> return@withLock AppResult.Failure(AppError.InvalidRss)
                    }
                }

                val parsedChannel = try {
                    RssParser.parse(content.xml, target.username, RoomConverters::serializeBlocks)
                } catch (_: RssParseSecurityException) {
                    return@withLock AppResult.Failure(AppError.InvalidRss)
                } catch (_: RssMalformedException) {
                    return@withLock AppResult.Failure(AppError.MalformedXml)
                } catch (_: Exception) {
                    return@withLock AppResult.Failure(AppError.MalformedXml)
                }

                // Enrich or seed fallback public profile cleanly without failing subscription on card hiccup
                runCatching {
                    profileRepository.ensureFallbackProfile(
                        username = target.username,
                        displayName = parsedChannel.displayName,
                        avatarUrl = parsedChannel.imageUrl
                    )
                    profileRepository.fetchAndCachePublicProfile(target.username, forceRefresh = false)
                }

                val now = System.currentTimeMillis()
                val subscriptionId = database.withTransaction {
                    ensureAccountRowExists(safeAccountId)

                    val currentExisting = existing ?: subscriptionDao.getByAccountAndUsername(safeAccountId, target.username)
                    val id = if (currentExisting != null) {
                        subscriptionDao.update(
                            currentExisting.copy(
                                archived = false,
                                notificationsEnabled = true,
                                feedStatus = FeedStatus.HEALTHY,
                                initialSyncCompleted = true,
                                lastSyncAttempt = now,
                                lastSuccessfulSync = now,
                                etag = content.etag,
                                lastModified = content.lastModified
                            )
                        )
                        publicationDao.unarchiveBySubscription(currentExisting.subscriptionId)
                        currentExisting.subscriptionId
                    } else {
                        val inserted = subscriptionDao.insert(
                            SubscriptionEntity(
                                ownerAccountId = safeAccountId,
                                username = target.username,
                                rssUrl = target.rssUrl,
                                profileUrl = target.profileUrl,
                                createdAt = now,
                                notificationsEnabled = true,
                                initialSyncCompleted = true,
                                lastSuccessfulSync = now,
                                lastSyncAttempt = now,
                                etag = content.etag,
                                lastModified = content.lastModified,
                                feedStatus = FeedStatus.HEALTHY,
                                archived = false
                            )
                        )
                        if (inserted > 0L) {
                            inserted
                        } else {
                            subscriptionDao.getByAccountAndUsername(safeAccountId, target.username)?.subscriptionId
                                ?: throw IllegalStateException("Subscription row missing after insert")
                        }
                    }

                    // Initial baseline import: NEVER generates notifications for historical items
                    upsertParsedItemsLocked(
                        accountId = safeAccountId,
                        subscriptionId = id,
                        username = target.username,
                        channel = parsedChannel,
                        now = now,
                        eligibleForNotifications = false
                    )
                    id
                }

                val profile = runCatching {
                    profileRepository.getCachedProfiles(listOf(target.username))[target.username]
                }.getOrNull()
                AppResult.Success(
                    SubscriptionItem(
                        subscriptionId = subscriptionId,
                        username = target.username,
                        displayName = profile?.displayName ?: parsedChannel.displayName,
                        avatarUrl = profile?.avatarUrl ?: parsedChannel.imageUrl,
                        rssUrl = target.rssUrl,
                        profileUrl = target.profileUrl,
                        notificationsEnabled = true,
                        initialSyncCompleted = true,
                        lastSuccessfulSync = now,
                        lastSyncAttempt = now,
                        feedStatus = FeedStatus.HEALTHY,
                        archived = false,
                        cachedPublicationCount = parsedChannel.items.size
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Failure(AppError.Unknown(t.message))
            }
        }
    }

    private suspend fun ensureAccountRowExists(accountId: String) {
        if (accountDao.getAccount(accountId) == null) {
            val isGuest = accountId == SettingsDataStore.GUEST_ACCOUNT_ID
            accountDao.upsert(
                AccountEntity(
                    localAccountId = accountId,
                    oauthSubject = null,
                    username = null,
                    displayName = if (isGuest) "Guest" else accountId,
                    avatarUrl = null,
                    coverUrl = null,
                    bio = null,
                    website = null,
                    profileUrl = null,
                    locale = null,
                    lastProfileSync = null,
                    guestAccount = isGuest
                )
            )
        }
    }

    suspend fun syncSingleSubscription(
        subscriptionId: Long,
        allowNotifications: Boolean = true
    ): AppResult<Int> {
        val mutex = perSubscriptionLocks.computeIfAbsent(subscriptionId) { Mutex() }
        return mutex.withLock {
            syncSemaphore.withPermit {
                val sub = subscriptionDao.getById(subscriptionId)
                    ?: return@withPermit AppResult.Success(0)
                if (sub.archived) return@withPermit AppResult.Success(0)

                val attemptAt = System.currentTimeMillis()
                val fetch = rssClient.fetchFeed(
                    rssUrl = sub.rssUrl,
                    etag = sub.etag,
                    lastModified = sub.lastModified
                )

                when (fetch) {
                    is AppResult.Failure -> {
                        val status = when (fetch.error) {
                            AppError.NotFound, AppError.Forbidden -> FeedStatus.UNAVAILABLE
                            else -> FeedStatus.ERROR
                        }
                        subscriptionDao.updateSyncMetadata(
                            subscriptionId = sub.subscriptionId,
                            attemptAt = attemptAt,
                            successAt = null,
                            etag = null,
                            lastModified = null,
                            status = status,
                            initialCompleted = sub.initialSyncCompleted
                        )
                        AppResult.Failure(fetch.error)
                    }
                    is AppResult.Success -> {
                        when (val outcome = fetch.value) {
                            is RssFetchOutcome.NotModified -> {
                                subscriptionDao.updateSyncMetadata(
                                    subscriptionId = sub.subscriptionId,
                                    attemptAt = attemptAt,
                                    successAt = attemptAt,
                                    etag = null,
                                    lastModified = null,
                                    status = FeedStatus.HEALTHY,
                                    initialCompleted = sub.initialSyncCompleted
                                )
                                AppResult.Success(0)
                            }
                            is RssFetchOutcome.Content -> {
                                val parsed = try {
                                    RssParser.parse(outcome.xml, sub.username, RoomConverters::serializeBlocks)
                                } catch (_: Exception) {
                                    subscriptionDao.updateSyncMetadata(
                                        subscriptionId = sub.subscriptionId,
                                        attemptAt = attemptAt,
                                        successAt = null,
                                        etag = null,
                                        lastModified = null,
                                        status = FeedStatus.ERROR,
                                        initialCompleted = sub.initialSyncCompleted
                                    )
                                    return@withPermit AppResult.Failure(AppError.MalformedXml)
                                }

                                runCatching {
                                    profileRepository.ensureFallbackProfile(
                                        username = sub.username,
                                        displayName = parsed.displayName,
                                        avatarUrl = parsed.imageUrl
                                    )
                                }

                                val canNotify = allowNotifications &&
                                    sub.initialSyncCompleted &&
                                    sub.notificationsEnabled

                                val newlyInserted = database.withTransaction {
                                    subscriptionDao.updateSyncMetadata(
                                        subscriptionId = sub.subscriptionId,
                                        attemptAt = attemptAt,
                                        successAt = attemptAt,
                                        etag = outcome.etag,
                                        lastModified = outcome.lastModified,
                                        status = FeedStatus.HEALTHY,
                                        initialCompleted = true
                                    )
                                    upsertParsedItemsLocked(
                                        accountId = sub.ownerAccountId,
                                        subscriptionId = sub.subscriptionId,
                                        username = sub.username,
                                        channel = parsed,
                                        now = attemptAt,
                                        eligibleForNotifications = canNotify
                                    )
                                }

                                if (newlyInserted.isNotEmpty() && canNotify) {
                                    val activeAccount = settingsDataStore.getActiveAccountId()
                                    val settings = settingsDataStore.settingsFlow.first()
                                    if (activeAccount != sub.ownerAccountId) {
                                        newlyInserted.forEach {
                                            notificationHistoryDao.updateDeliveryState(
                                                sub.ownerAccountId,
                                                it.publicationId,
                                                "SKIPPED_INACTIVE_ACCOUNT"
                                            )
                                        }
                                    } else if (!settings.globalNotificationsEnabled) {
                                        newlyInserted.forEach {
                                            notificationHistoryDao.updateDeliveryState(
                                                sub.ownerAccountId,
                                                it.publicationId,
                                                "MUTED_GLOBAL"
                                            )
                                        }
                                        settingsDataStore.recordNotificationDeliveryStatus("MUTED_GLOBAL")
                                    } else {
                                        val dispatch = notificationManager.notifyNewPublications(
                                            items = newlyInserted,
                                            includePreviews = settings.notificationPreviewsEnabled,
                                            enableGrouping = settings.notificationGroupingEnabled
                                        )
                                        val state = if (dispatch.delivered > 0) {
                                            "DELIVERED"
                                        } else {
                                            "BLOCKED:${dispatch.blockedReason ?: "UNKNOWN"}"
                                        }
                                        newlyInserted.forEach {
                                            notificationHistoryDao.updateDeliveryState(
                                                sub.ownerAccountId,
                                                it.publicationId,
                                                state
                                            )
                                        }
                                        settingsDataStore.recordNotificationDeliveryStatus(state)
                                    }
                                }
                                AppResult.Success(newlyInserted.size)
                            }
                        }
                    }
                }
            }
        }
    }

    suspend fun syncAllActiveSubscriptions(
        accountId: String? = null,
        allowNotifications: Boolean = true
    ): SyncRunSummary = coroutineScope {
        val targetAccount = accountId ?: settingsDataStore.getActiveAccountId()
        val subs = subscriptionDao.getActiveSubscriptions(targetAccount)
        val nowStart = System.currentTimeMillis()
        if (subs.isEmpty()) {
            settingsDataStore.recordSyncStatus(nowStart, safeError = null, succeeded = true)
            return@coroutineScope SyncRunSummary(0, 0, 0, null)
        }

        val results = subs.map { sub ->
            async { syncSingleSubscription(sub.subscriptionId, allowNotifications) }
        }.awaitAll()

        var totalNew = 0
        var anySuccess = false
        var lastError: AppError? = null
        results.forEach { res ->
            when (res) {
                is AppResult.Success -> {
                    anySuccess = true
                    totalNew += res.value
                }
                is AppResult.Failure -> lastError = res.error
            }
        }

        val now = System.currentTimeMillis()
        settingsDataStore.recordSyncStatus(
            timestampMillis = now,
            safeError = lastError?.let { LogRedactor.redact("${it.code}: ${it.safeDetail.orEmpty()}") },
            succeeded = (lastError == null || anySuccess)
        )
        pruneExpiredPublicationsIfConfigured(targetAccount)

        SyncRunSummary(
            syncedSubscriptions = subs.size,
            newPublicationsCount = totalNew,
            notifiedCount = if (allowNotifications) totalNew else 0,
            lastError = lastError
        )
    }

    private suspend fun upsertParsedItemsLocked(
        accountId: String,
        subscriptionId: Long,
        username: String,
        channel: ParsedRssChannel,
        now: Long,
        eligibleForNotifications: Boolean
    ): List<PendingPostNotification> {
        val newlyDetected = mutableListOf<PendingPostNotification>()
        val cachedProfile = profileRepository.getCachedProfiles(listOf(username))[username]
        val authorName = cachedProfile?.displayName ?: channel.displayName

        for (item in channel.items) {
            val existingPub = publicationDao.getById(item.publicationId)
            if (existingPub == null) {
                publicationDao.upsert(
                    PublicationEntity(
                        publicationId = item.publicationId,
                        canonicalUrl = item.canonicalUrl,
                        originalGuid = item.originalGuid,
                        sourceUsername = username,
                        title = item.title,
                        summary = item.sanitizedSummary,
                        sanitizedContent = item.sanitizedBlocksJson,
                        publishedAt = item.publishedAtMillis,
                        dateValidity = item.dateValidity,
                        firstDetectedAt = now,
                        lastUpdatedAt = now,
                        categoriesJson = RoomConverters.serializeStringList(item.categories),
                        mediaReferencesJson = RoomConverters.serializeStringList(item.mediaReferences),
                        contentHash = item.contentHash
                    )
                )
            } else if (existingPub.contentHash != item.contentHash) {
                // Updated existing publication: update body/hash, preserve reading state, DO NOT notify
                publicationDao.upsert(
                    existingPub.copy(
                        title = item.title,
                        summary = item.sanitizedSummary,
                        sanitizedContent = item.sanitizedBlocksJson,
                        publishedAt = item.publishedAtMillis ?: existingPub.publishedAt,
                        dateValidity = if (item.publishedAtMillis != null) item.dateValidity else existingPub.dateValidity,
                        lastUpdatedAt = now,
                        categoriesJson = RoomConverters.serializeStringList(item.categories),
                        mediaReferencesJson = RoomConverters.serializeStringList(item.mediaReferences),
                        contentHash = item.contentHash
                    )
                )
            }

            val alreadyLinked = publicationDao.hasAccountPublication(accountId, item.publicationId)
            if (!alreadyLinked) {
                publicationDao.insertAccountLink(
                    AccountPublicationEntity(
                        ownerAccountId = accountId,
                        publicationId = item.publicationId,
                        subscriptionId = subscriptionId,
                        readStatus = false,
                        archivedStatus = false,
                        firstImportedAt = now
                    )
                )

                if (eligibleForNotifications) {
                    val insertedNotifId = notificationHistoryDao.insert(
                        NotificationHistoryEntity(
                            ownerAccountId = accountId,
                            publicationId = item.publicationId,
                            detectedAt = now,
                            deliveryState = "PENDING_DISPATCH",
                            notificationReadStatus = false
                        )
                    )
                    if (insertedNotifId > 0L) {
                        newlyDetected += PendingPostNotification(
                            publicationId = item.publicationId,
                            sourceUsername = username,
                            authorDisplayName = authorName,
                            title = item.title,
                            summary = item.sanitizedSummary,
                            canonicalUrl = item.canonicalUrl
                        )
                    }
                }
            }
        }
        return newlyDetected
    }

    suspend fun setSubscriptionNotifications(subscriptionId: Long, enabled: Boolean) {
        subscriptionDao.setNotificationsEnabled(subscriptionId, enabled)
    }

    suspend fun unfollow(subscriptionId: Long, retainAsArchived: Boolean) {
        database.withTransaction {
            if (retainAsArchived) {
                subscriptionDao.archiveSubscription(subscriptionId, FeedStatus.ARCHIVED)
                publicationDao.archiveBySubscription(subscriptionId)
            } else {
                publicationDao.deleteLinksBySubscription(subscriptionId)
                subscriptionDao.deleteById(subscriptionId)
                publicationDao.deleteOrphanPublications()
            }
        }
    }

    suspend fun setPublicationRead(accountId: String, publicationId: String, read: Boolean) {
        publicationDao.setReadStatus(accountId, publicationId, read)
    }

    suspend fun markNotificationRead(notificationId: Long) {
        notificationHistoryDao.markAsRead(notificationId)
    }

    suspend fun markNotificationReadByPublication(accountId: String, publicationId: String) {
        notificationHistoryDao.markAsReadByPublication(accountId, publicationId)
    }

    suspend fun markAllNotificationsRead(accountId: String) {
        notificationHistoryDao.markAllAsRead(accountId)
    }

    suspend fun clearNotificationHistory(accountId: String) {
        notificationHistoryDao.clearHistory(accountId)
    }

    suspend fun clearCachedPublications(accountId: String) {
        database.withTransaction {
            publicationDao.deleteAllLinksForAccount(accountId)
            publicationDao.deleteOrphanPublications()
        }
    }

    suspend fun importGuestSubscriptions(targetAccountId: String) {
        if (targetAccountId == SettingsDataStore.GUEST_ACCOUNT_ID) return
        val guestSubs = subscriptionDao.getActiveSubscriptions(SettingsDataStore.GUEST_ACCOUNT_ID)
        val now = System.currentTimeMillis()
        for (sub in guestSubs) {
            val existing = subscriptionDao.getByAccountAndUsername(targetAccountId, sub.username)
            if (existing == null) {
                val newSubId = subscriptionDao.insert(
                    SubscriptionEntity(
                        ownerAccountId = targetAccountId,
                        username = sub.username,
                        rssUrl = sub.rssUrl,
                        profileUrl = sub.profileUrl,
                        createdAt = now,
                        notificationsEnabled = sub.notificationsEnabled,
                        initialSyncCompleted = false,
                        lastSuccessfulSync = null,
                        lastSyncAttempt = null,
                        etag = null,
                        lastModified = null,
                        feedStatus = FeedStatus.HEALTHY,
                        archived = false
                    )
                )
                syncSingleSubscription(newSubId, allowNotifications = false)
            }
        }
    }

    private suspend fun pruneExpiredPublicationsIfConfigured(accountId: String) {
        val retentionDays = settingsDataStore.settingsFlow.first().cacheRetention.days ?: return
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        database.withTransaction {
            publicationDao.pruneOldReadLinks(accountId, cutoff)
            publicationDao.deleteOrphanPublications()
        }
    }

    private fun FeedRowTuple.toDomain(): FeedPublication {
        return FeedPublication(
            publicationId = publication.publicationId,
            canonicalUrl = publication.canonicalUrl,
            sourceUsername = publication.sourceUsername,
            authorDisplayName = authorDisplayName ?: publication.sourceUsername,
            authorAvatarUrl = authorAvatarUrl,
            authorNamePerk = RoomConverters.deserializeNamePerk(authorNamePerkJson),
            authorGrowthLevel = authorGrowthLevel,
            authorGrowthName = authorGrowthName,
            authorGrowthBadgeUrl = authorGrowthBadgeUrl,
            title = publication.title,
            summary = publication.summary,
            blocks = RoomConverters.deserializeBlocks(publication.sanitizedContent),
            publishedAtMillis = publication.publishedAt,
            dateValidity = publication.dateValidity,
            firstDetectedAtMillis = publication.firstDetectedAt,
            categories = RoomConverters.deserializeStringList(publication.categoriesJson),
            mediaUrls = RoomConverters.deserializeStringList(publication.mediaReferencesJson),
            isRead = readStatus,
            isArchived = archivedStatus
        )
    }

    companion object {
        private const val MAX_CONCURRENT_FEED_SYNC = 3
    }
}
