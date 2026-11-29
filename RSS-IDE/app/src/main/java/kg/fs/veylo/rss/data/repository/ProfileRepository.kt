package kg.fs.veylo.rss.data.repository

import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.local.dao.AccountDao
import kg.fs.veylo.rss.data.local.dao.PublicProfileDao
import kg.fs.veylo.rss.data.local.dao.SearchHistoryDao
import kg.fs.veylo.rss.data.local.database.RoomConverters
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.PublicProfileEntity
import kg.fs.veylo.rss.data.local.entity.SearchHistoryEntity
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.data.remote.mcp.McpUserDto
import kg.fs.veylo.rss.data.remote.profile.UserCardClient
import kg.fs.veylo.rss.domain.PublicProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class ProfileRepository(
    private val mcpSearchClient: McpSearchClient,
    private val userCardClient: UserCardClient,
    private val publicProfileDao: PublicProfileDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val accountDao: AccountDao? = null
) {
    private val enrichmentSemaphore = Semaphore(MAX_CONCURRENT_ENRICHMENT)

    suspend fun searchUsers(
        accountId: String,
        query: String,
        limit: Int = McpSearchClient.DEFAULT_LIMIT,
        recordHistory: Boolean = true
    ): AppResult<List<McpUserDto>> {
        val result = mcpSearchClient.searchUsers(query, limit)
        if (result is AppResult.Success && recordHistory) {
            val trimmed = query.trim()
            if (trimmed.isNotEmpty()) {
                val safeAccountId = accountId.ifBlank { SettingsDataStore.GUEST_ACCOUNT_ID }
                if (accountDao != null && accountDao.getAccount(safeAccountId) == null) {
                    accountDao.upsert(
                        AccountEntity(
                            localAccountId = safeAccountId,
                            oauthSubject = null,
                            username = null,
                            displayName = if (safeAccountId == SettingsDataStore.GUEST_ACCOUNT_ID) "Guest" else safeAccountId,
                            avatarUrl = null,
                            coverUrl = null,
                            bio = null,
                            website = null,
                            profileUrl = null,
                            locale = null,
                            lastProfileSync = null,
                            guestAccount = safeAccountId == SettingsDataStore.GUEST_ACCOUNT_ID
                        )
                    )
                }
                searchHistoryDao.upsert(
                    SearchHistoryEntity(
                        ownerAccountId = safeAccountId,
                        query = trimmed,
                        lastUsedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        return result
    }

    fun observeSearchHistory(accountId: String): Flow<List<String>> {
        return searchHistoryDao.observeRecentSearches(accountId).map { rows -> rows.map { it.query } }
    }

    suspend fun deleteSearchHistoryItem(accountId: String, query: String) {
        searchHistoryDao.deleteQuery(accountId, query)
    }

    suspend fun clearSearchHistory(accountId: String) {
        searchHistoryDao.clearForAccount(accountId)
    }

    fun observePublicProfile(username: String): Flow<PublicProfile?> {
        return publicProfileDao.observeProfile(username.trim().lowercase()).map { it?.toDomain() }
    }

    suspend fun getCachedProfiles(usernames: List<String>): Map<String, PublicProfile> {
        if (usernames.isEmpty()) return emptyMap()
        return publicProfileDao.getProfiles(usernames.map { it.lowercase() })
            .associate { it.username to it.toDomain() }
    }

    suspend fun fetchAndCachePublicProfile(
        username: String,
        forceRefresh: Boolean = false
    ): AppResult<PublicProfile> {
        val normalized = username.trim().removePrefix("@").lowercase()
        val cached = publicProfileDao.getProfile(normalized)
        val now = System.currentTimeMillis()

        if (!forceRefresh && cached != null && (now - cached.lastFetchedAt) < PROFILE_CACHE_TTL_MS) {
            return AppResult.Success(cached.toDomain())
        }

        return enrichmentSemaphore.withPermit {
            when (val remote = userCardClient.fetchUserCard(normalized)) {
                is AppResult.Success -> {
                    publicProfileDao.upsert(remote.value.toEntity())
                    remote
                }
                is AppResult.Failure -> {
                    if (cached != null && !forceRefresh) {
                        AppResult.Success(cached.toDomain())
                    } else {
                        remote
                    }
                }
            }
        }
    }

    suspend fun ensureFallbackProfile(
        username: String,
        displayName: String,
        avatarUrl: String?
    ) {
        val normalized = username.trim().lowercase()
        val existing = publicProfileDao.getProfile(normalized)
        if (existing == null) {
            publicProfileDao.upsert(
                PublicProfileEntity(
                    username = normalized,
                    displayName = displayName,
                    avatarPath = null,
                    coverPath = null,
                    avatarUrl = avatarUrl,
                    coverUrl = null,
                    bio = null,
                    website = null,
                    github = null,
                    accountType = null,
                    staff = false,
                    createdAt = null,
                    growthId = null,
                    growthLevel = null,
                    growthName = null,
                    growthBadgeUrl = null,
                    namePerkJson = null,
                    avatarEffectJson = null,
                    badgesJson = null,
                    managedBoardsJson = null,
                    managedTopicsJson = null,
                    publicStatsJson = null,
                    followersMasked = false,
                    lastFetchedAt = 0L
                )
            )
        }
    }

    private fun PublicProfile.toEntity(): PublicProfileEntity = PublicProfileEntity(
        username = username.lowercase(),
        displayName = displayName,
        avatarPath = null,
        coverPath = null,
        avatarUrl = avatarUrl,
        coverUrl = coverUrl,
        bio = bio,
        website = website,
        github = github,
        accountType = accountType,
        staff = staff,
        createdAt = createdAt,
        growthId = growthId,
        growthLevel = growthLevel,
        growthName = growthName,
        growthBadgeUrl = growthBadgePngUrl,
        namePerkJson = RoomConverters.serializeNamePerk(namePerk),
        avatarEffectJson = RoomConverters.serializeAvatarEffect(avatarEffect),
        badgesJson = RoomConverters.serializeBadges(badges),
        managedBoardsJson = RoomConverters.serializeStringList(managedBoards),
        managedTopicsJson = RoomConverters.serializeStringList(managedTopics),
        publicStatsJson = RoomConverters.serializeStats(stats),
        followersMasked = stats?.followersMasked ?: false,
        lastFetchedAt = lastFetchedAt
    )

    private fun PublicProfileEntity.toDomain(): PublicProfile = PublicProfile(
        username = username,
        displayName = displayName,
        avatarUrl = avatarUrl,
        coverUrl = coverUrl,
        bio = bio,
        website = website,
        github = github,
        accountType = accountType,
        staff = staff,
        createdAt = createdAt,
        growthId = growthId,
        growthLevel = growthLevel,
        growthName = growthName,
        growthBadgePngUrl = growthBadgeUrl,
        namePerk = RoomConverters.deserializeNamePerk(namePerkJson),
        avatarEffect = RoomConverters.deserializeAvatarEffect(avatarEffectJson),
        badges = RoomConverters.deserializeBadges(badgesJson),
        managedBoards = RoomConverters.deserializeStringList(managedBoardsJson),
        managedTopics = RoomConverters.deserializeStringList(managedTopicsJson),
        stats = RoomConverters.deserializeStats(publicStatsJson),
        lastFetchedAt = lastFetchedAt
    )

    companion object {
        private const val PROFILE_CACHE_TTL_MS = 10 * 60 * 1000L
        private const val MAX_CONCURRENT_ENRICHMENT = 3
    }
}
