package kg.fs.veylo.rss.ui.screens.explore

import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.data.repository.FeedRepository
import kg.fs.veylo.rss.data.repository.ProfileRepository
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
    val query: String = "",
    val isSearching: Boolean = false,
    val hasExecutedSearch: Boolean = false,
    val results: List<ExploreUserResult> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val error: AppError? = null,
    val followMessageError: AppError? = null,
    val ghostWarningUsername: String? = null
)

class ExploreController(
    private val scope: CoroutineScope,
    private val profileRepository: ProfileRepository,
    private val feedRepository: FeedRepository
) {
    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var activeAccountId: String = "guest"
    private var activeFollowedUsernames: Set<String> = emptySet()
    private var lastExecutedQuery: String? = null
    private var searchJob: Job? = null
    private var historyJob: Job? = null
    private var followingJob: Job? = null

    fun bindAccount(accountId: String) {
        if (activeAccountId == accountId && historyJob != null) return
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
                        results = state.results.map { row ->
                            row.copy(isLocallyFollowing = row.username.lowercase() in followed)
                        }
                    )
                }
            }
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
            lastExecutedQuery = null
            _uiState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = false,
                    results = emptyList(),
                    error = null
                )
            }
            return
        }

        searchJob = scope.launch {
            delay(400L)
            executeSearch(trimmed, recordHistory = false)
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
        searchJob = scope.launch {
            executeSearch(trimmed, recordHistory = true, force = true)
        }
    }

    private suspend fun executeSearch(
        trimmedQuery: String,
        recordHistory: Boolean,
        force: Boolean = false
    ) {
        if (!force && trimmedQuery == lastExecutedQuery && _uiState.value.hasExecutedSearch) {
            return
        }
        _uiState.update { it.copy(isSearching = true, error = null) }

        try {
            when (val result = profileRepository.searchUsers(activeAccountId, trimmedQuery, McpSearchClient.MAX_LIMIT, recordHistory)) {
                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            hasExecutedSearch = true,
                            error = result.error
                        )
                    }
                }
                is AppResult.Success -> {
                    lastExecutedQuery = trimmedQuery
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

                    // Progressively enrich visible results without blocking the list
                    enrichResultsInBackground(initialRows.map { it.username })
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(
                    isSearching = false,
                    hasExecutedSearch = true,
                    error = AppError.Unknown(t.message)
                )
            }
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

    fun followUser(username: String, isFederatedGhost: Boolean, onSubscribed: () -> Unit) {
        val normalized = username.lowercase()
        _uiState.update { state ->
            state.copy(
                followMessageError = null,
                ghostWarningUsername = null,
                results = state.results.map {
                    if (it.username.equals(username, ignoreCase = true)) it.copy(isSubscribing = true) else it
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
                    results = state.results.map {
                        if (it.username.equals(username, ignoreCase = true)) it.copy(isSubscribing = false) else it
                    },
                    followMessageError = (res as? AppResult.Failure)?.error,
                    ghostWarningUsername = if (res is AppResult.Failure && isFederatedGhost) username else null
                )
            }
            if (res is AppResult.Success) {
                onSubscribed()
            }
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        lastExecutedQuery = null
        _uiState.update {
            it.copy(
                query = "",
                isSearching = false,
                hasExecutedSearch = false,
                results = emptyList(),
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
