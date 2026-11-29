package kg.fs.veylo.rss.ui.screens.explore

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.data.remote.explore.SeusExploreClient
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.data.repository.FeedRepository
import kg.fs.veylo.rss.data.repository.ProfileRepository
import kg.fs.veylo.rss.domain.ExploreBoardItem
import kg.fs.veylo.rss.domain.ExploreCategory
import kg.fs.veylo.rss.domain.ExploreCommentItem
import kg.fs.veylo.rss.domain.ExplorePostItem
import kg.fs.veylo.rss.domain.ExploreTopicItem
import kg.fs.veylo.rss.domain.ExploreUserResult
import kg.fs.veylo.rss.domain.PublicProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(
    val selectedCategory: ExploreCategory = ExploreCategory.POSTS,
    val query: String = "",
    val isLoadingInitialFeed: Boolean = false,
    val initialFeedError: AppError? = null,
    val publicFeed: List<ExplorePostItem> = emptyList(),
    val boardsCatalog: List<ExploreBoardItem> = emptyList(),
    val isSearching: Boolean = false,
    val hasExecutedSearch: Boolean = false,
    val results: List<ExploreUserResult> = emptyList(),
    val searchedPosts: List<ExplorePostItem> = emptyList(),
    val searchedTopics: List<ExploreTopicItem> = emptyList(),
    val searchedBoards: List<ExploreBoardItem> = emptyList(),
    val searchedComments: List<ExploreCommentItem> = emptyList(),
    val followingUsernames: Set<String> = emptySet(),
    val subscribingUsernames: Set<String> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val error: AppError? = null,
    val followMessageError: AppError? = null,
    val ghostWarningUsername: String? = null
)

class ExploreController(
    private val scope: CoroutineScope,
    private val profileRepository: ProfileRepository,
    private val feedRepository: FeedRepository,
    private val mcpSearchClient: McpSearchClient,
    private val seusExploreClient: SeusExploreClient
) {
    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var activeAccountId: String = "guest"
    private var activeFollowedUsernames: Set<String> = emptySet()
    private var lastExecutedKey: String? = null
    private var searchJob: Job? = null
    private var historyJob: Job? = null
    private var followingJob: Job? = null
    private var initialFeedLoadedOnce = false

    fun bindAccount(accountId: String) {
        val isFirstBind = historyJob == null
        if (activeAccountId == accountId && !isFirstBind) return
        activeAccountId = accountId

        historyJob?.cancel()
        historyJob = scope.launch {
            profileRepository.observeSearchHistory(accountId).collectLatest { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }

        followingJob?.cancel()
        followingJob = scope.launch {
            feedRepository.observeActiveSubscriptionUsernames(accountId).collectLatest { followed ->
                activeFollowedUsernames = followed
                _uiState.update { state ->
                    state.copy(
                        followingUsernames = followed,
                        publicFeed = state.publicFeed.map { post ->
                            post.copy(isLocallyFollowingAuthor = post.authorUsername.lowercase() in followed)
                        },
                        searchedPosts = state.searchedPosts.map { post ->
                            post.copy(isLocallyFollowingAuthor = post.authorUsername.lowercase() in followed)
                        },
                        results = state.results.map { row ->
                            row.copy(isLocallyFollowing = row.username.lowercase() in followed)
                        }
                    )
                }
            }
        }

        if (!initialFeedLoadedOnce) {
            initialFeedLoadedOnce = true
            refreshExplore(force = false)
        }
    }

    fun refreshExplore(force: Boolean = true) {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            submitSearchNow(trimmed)
            return
        }
        if (_uiState.value.isLoadingInitialFeed && !force) return

        scope.launch {
            _uiState.update { it.copy(isLoadingInitialFeed = true, initialFeedError = null) }
            val feedDeferred = async { seusExploreClient.fetchPublicFeed(limit = 25, offset = 0) }
            val boardsDeferred = async { seusExploreClient.fetchBoards() }
            val feedRes = feedDeferred.await()
            val boardsRes = boardsDeferred.await()

            val followed = activeFollowedUsernames
            when (feedRes) {
                is AppResult.Success -> {
                    val mappedPosts = feedRes.value.map { post ->
                        post.copy(isLocallyFollowingAuthor = post.authorUsername.lowercase() in followed)
                    }
                    val boards = (boardsRes as? AppResult.Success)?.value
                        ?: _uiState.value.boardsCatalog
                    _uiState.update {
                        it.copy(
                            isLoadingInitialFeed = false,
                            initialFeedError = null,
                            publicFeed = mappedPosts,
                            boardsCatalog = boards
                        )
                    }
                }
                is AppResult.Failure -> {
                    val boards = (boardsRes as? AppResult.Success)?.value
                        ?: _uiState.value.boardsCatalog
                    _uiState.update {
                        it.copy(
                            isLoadingInitialFeed = false,
                            initialFeedError = feedRes.error,
                            boardsCatalog = boards
                        )
                    }
                }
            }
        }
    }

    fun onCategorySelected(category: ExploreCategory) {
        if (_uiState.value.selectedCategory == category) return
        _uiState.update { it.copy(selectedCategory = category, error = null) }
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            searchJob?.cancel()
            searchJob = scope.launch {
                executeSearch(trimmed, category, recordHistory = false, force = true)
            }
        } else if (category == ExploreCategory.COMMUNITIES && _uiState.value.boardsCatalog.isEmpty()) {
            refreshExplore(force = true)
        }
    }

    fun onQueryChanged(raw: String) {
        if (raw.length > McpSearchClient.MAX_QUERY_LENGTH) {
            _uiState.update { it.copy(error = AppError.QueryTooLong) }
            return
        }
        _uiState.update { it.copy(query = raw, error = null) }

        val trimmed = raw.trim()
        searchJob?.cancel()

        if (trimmed.isEmpty()) {
            lastExecutedKey = null
            _uiState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = false,
                    results = emptyList(),
                    searchedPosts = emptyList(),
                    searchedTopics = emptyList(),
                    searchedBoards = emptyList(),
                    searchedComments = emptyList(),
                    error = null
                )
            }
            return
        }

        val currentCategory = _uiState.value.selectedCategory
        searchJob = scope.launch {
            delay(400L)
            executeSearch(trimmed, currentCategory, recordHistory = false)
        }
    }

    fun submitSearchNow(overrideQuery: String? = null) {
        val raw = overrideQuery ?: _uiState.value.query
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.length > McpSearchClient.MAX_QUERY_LENGTH) {
            _uiState.update { it.copy(error = AppError.QueryTooLong) }
            return
        }
        searchJob?.cancel()
        _uiState.update { it.copy(query = trimmed, error = null) }
        val currentCategory = _uiState.value.selectedCategory
        searchJob = scope.launch {
            executeSearch(trimmed, currentCategory, recordHistory = true, force = true)
        }
    }

    private suspend fun executeSearch(
        trimmedQuery: String,
        category: ExploreCategory,
        recordHistory: Boolean,
        force: Boolean = false
    ) {
        val executionKey = "${category.name}::$trimmedQuery"
        if (!force && executionKey == lastExecutedKey && _uiState.value.hasExecutedSearch) {
            return
        }
        _uiState.update { it.copy(isSearching = true, error = null) }

        try {
            if (recordHistory) {
                runCatching { profileRepository.recordSearchQuery(activeAccountId, trimmedQuery) }
            }

            when (category) {
                ExploreCategory.USERS -> {
                    when (val result = profileRepository.searchUsers(activeAccountId, trimmedQuery, McpSearchClient.MAX_LIMIT, recordHistory = false)) {
                        is AppResult.Failure -> setSearchFailure(result.error)
                        is AppResult.Success -> {
                            lastExecutedKey = executionKey
                            val dtos = result.value
                            val cachedMap = profileRepository.getCachedProfiles(dtos.map { it.username })
                            val initialRows = dtos.map { dto ->
                                val normalized = dto.username.lowercase()
                                ExploreUserResult(
                                    username = dto.username,
                                    displayName = dto.displayName?.takeIf { it.isNotBlank() } ?: dto.username,
                                    isFederatedGhost = dto.ghost,
                                    enrichedProfile = cachedMap[normalized],
                                    isLocallyFollowing = normalized in activeFollowedUsernames
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    isSearching = false,
                                    hasExecutedSearch = true,
                                    results = initialRows,
                                    error = null
                                )
                            }
                            enrichResultsInBackground(initialRows.map { it.username })
                        }
                    }
                }
                ExploreCategory.POSTS -> {
                    when (val result = mcpSearchClient.searchPublicPosts(trimmedQuery, McpSearchClient.MAX_LIMIT)) {
                        is AppResult.Failure -> setSearchFailure(result.error)
                        is AppResult.Success -> {
                            lastExecutedKey = executionKey
                            val mapped = result.value.map { dto ->
                                val uname = dto.author?.trim()?.removePrefix("@").orEmpty().ifBlank { "s.eus" }
                                val parsedDate = DateTimeUtils.parseRssOrIsoDate(dto.publishedAt)
                                ExplorePostItem(
                                    postId = dto.id,
                                    publicId = null,
                                    title = dto.title.trim().ifEmpty { dto.summary?.trim()?.take(80).orEmpty().ifBlank { dto.id } },
                                    summary = dto.summary?.trim().orEmpty(),
                                    contentPreview = dto.summary?.trim(),
                                    imageUrl = null,
                                    canonicalUrl = "${NetworkConfig.SEUS_ORIGIN}/post/${dto.id}",
                                    authorUsername = uname,
                                    authorDisplayName = uname,
                                    authorAvatarUrl = null,
                                    authorNamePerk = null,
                                    authorStaff = false,
                                    publishedAtMillis = parsedDate.epochMillis,
                                    dateValidity = parsedDate.validity,
                                    topics = emptyList(),
                                    boardName = null,
                                    boardSlug = null,
                                    likeCount = 0,
                                    commentCount = 0,
                                    repostCount = 0,
                                    views = 0,
                                    isLocallyFollowingAuthor = uname.lowercase() in activeFollowedUsernames
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    isSearching = false,
                                    hasExecutedSearch = true,
                                    searchedPosts = mapped,
                                    error = null
                                )
                            }
                        }
                    }
                }
                ExploreCategory.TOPICS -> {
                    when (val result = mcpSearchClient.searchTopics(trimmedQuery, McpSearchClient.MAX_LIMIT)) {
                        is AppResult.Failure -> setSearchFailure(result.error)
                        is AppResult.Success -> {
                            lastExecutedKey = executionKey
                            val mapped = result.value.map { dto ->
                                val slug = dto.slug.ifBlank { dto.id }
                                ExploreTopicItem(
                                    id = dto.id.ifBlank { slug },
                                    slug = slug,
                                    name = dto.name.ifBlank { slug },
                                    description = dto.description?.takeIf { it.isNotBlank() },
                                    webUrl = "${NetworkConfig.SEUS_ORIGIN}/topics/$slug"
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    isSearching = false,
                                    hasExecutedSearch = true,
                                    searchedTopics = mapped,
                                    error = null
                                )
                            }
                        }
                    }
                }
                ExploreCategory.COMMUNITIES -> {
                    when (val result = mcpSearchClient.searchBoards(trimmedQuery, McpSearchClient.MAX_LIMIT)) {
                        is AppResult.Failure -> setSearchFailure(result.error)
                        is AppResult.Success -> {
                            lastExecutedKey = executionKey
                            val catalogBySlug = _uiState.value.boardsCatalog.associateBy { it.slug.lowercase() }
                            val mapped = result.value.map { dto ->
                                val slug = dto.slug.ifBlank { dto.id }
                                val cachedBoard = catalogBySlug[slug.lowercase()]
                                ExploreBoardItem(
                                    id = dto.id.ifBlank { slug },
                                    slug = slug,
                                    name = dto.name.ifBlank { slug },
                                    description = dto.description?.takeIf { it.isNotBlank() } ?: cachedBoard?.description,
                                    icon = cachedBoard?.icon,
                                    colorHex = cachedBoard?.colorHex,
                                    coverUrl = cachedBoard?.coverUrl,
                                    postCount = cachedBoard?.postCount ?: 0,
                                    webUrl = "${NetworkConfig.SEUS_ORIGIN}/boards/$slug"
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    isSearching = false,
                                    hasExecutedSearch = true,
                                    searchedBoards = mapped,
                                    error = null
                                )
                            }
                        }
                    }
                }
                ExploreCategory.COMMENTS -> {
                    when (val result = mcpSearchClient.searchComments(trimmedQuery, McpSearchClient.MAX_LIMIT)) {
                        is AppResult.Failure -> setSearchFailure(result.error)
                        is AppResult.Success -> {
                            lastExecutedKey = executionKey
                            val mapped = result.value.map { dto ->
                                ExploreCommentItem(
                                    commentId = dto.commentId.ifBlank { "${dto.postId}_${dto.hashCode()}" },
                                    postId = dto.postId,
                                    excerpt = dto.excerpt,
                                    authorUsername = dto.authorUsername?.takeIf { it.isNotBlank() },
                                    createdAt = dto.createdAt
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    isSearching = false,
                                    hasExecutedSearch = true,
                                    searchedComments = mapped,
                                    error = null
                                )
                            }
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            setSearchFailure(AppError.Unknown(t.message))
        }
    }

    private fun setSearchFailure(error: AppError) {
        _uiState.update {
            it.copy(
                isSearching = false,
                hasExecutedSearch = true,
                error = error
            )
        }
    }

    private fun enrichResultsInBackground(usernames: List<String>) {
        if (usernames.isEmpty()) return
        scope.launch {
            try {
                val enriched: List<Pair<String, PublicProfile?>> = usernames.map { uname ->
                    async {
                        val res = runCatching {
                            profileRepository.fetchAndCachePublicProfile(uname, forceRefresh = false)
                        }.getOrNull()
                        uname.lowercase() to (res as? AppResult.Success)?.value
                    }
                }.awaitAll()

                val byUsername = enriched.toMap()
                _uiState.update { state ->
                    state.copy(
                        results = state.results.map { row ->
                            val card = byUsername[row.username.lowercase()]
                            if (card != null) {
                                row.copy(
                                    displayName = card.displayName,
                                    enrichedProfile = card
                                )
                            } else {
                                row
                            }
                        }
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Enrichment is best-effort and must never crash Explore
            }
        }
    }

    fun followUser(username: String, isFederatedGhost: Boolean = false, onSubscribed: () -> Unit) {
        val normalized = username.trim().removePrefix("@").lowercase()
        if (normalized.isBlank()) return
        _uiState.update { state ->
            state.copy(
                followMessageError = null,
                ghostWarningUsername = null,
                subscribingUsernames = state.subscribingUsernames + normalized,
                results = state.results.map {
                    if (it.username.equals(normalized, ignoreCase = true)) it.copy(isSubscribing = true) else it
                }
            )
        }
        scope.launch {
            val res = try {
                feedRepository.subscribe(activeAccountId, normalized)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Failure(AppError.Unknown(t.message))
            }
            _uiState.update { state ->
                state.copy(
                    subscribingUsernames = state.subscribingUsernames - normalized,
                    results = state.results.map {
                        if (it.username.equals(normalized, ignoreCase = true)) it.copy(isSubscribing = false) else it
                    },
                    followMessageError = (res as? AppResult.Failure)?.error,
                    ghostWarningUsername = if (res is AppResult.Failure && isFederatedGhost) normalized else null
                )
            }
            if (res is AppResult.Success) {
                onSubscribed()
            }
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        lastExecutedKey = null
        _uiState.update {
            it.copy(
                query = "",
                isSearching = false,
                hasExecutedSearch = false,
                results = emptyList(),
                searchedPosts = emptyList(),
                searchedTopics = emptyList(),
                searchedBoards = emptyList(),
                searchedComments = emptyList(),
                error = null
            )
        }
    }

    fun deleteHistoryQuery(query: String) {
        scope.launch { runCatching { profileRepository.deleteSearchHistoryItem(activeAccountId, query) } }
    }

    fun clearAllHistory() {
        scope.launch { runCatching { profileRepository.clearSearchHistory(activeAccountId) } }
    }

    fun dismissFollowError() {
        _uiState.update { it.copy(followMessageError = null, ghostWarningUsername = null) }
    }
}
