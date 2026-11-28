package kg.fs.veylo.rss.auth

import kg.fs.veylo.rss.core.security.SecureTokenStorage
import kg.fs.veylo.rss.core.security.StoredOAuthTokens
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.local.dao.AccountDao
import kg.fs.veylo.rss.data.local.dao.SubscriptionDao
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.remote.oauth.OAuthClient
import kg.fs.veylo.rss.data.repository.FeedRepository
import kg.fs.veylo.rss.data.repository.ProfileRepository
import kg.fs.veylo.rss.domain.AccountProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class AuthProgressState {
    data object Idle : AuthProgressState()
    data object Authorizing : AuthProgressState()
    data class PromptGuestImport(val guestSubscriptionCount: Int) : AuthProgressState()
    data class Error(val error: AppError) : AuthProgressState()
}

class AuthRepository(
    private val oauthClient: OAuthClient,
    private val tokenStorage: SecureTokenStorage,
    private val accountDao: AccountDao,
    private val subscriptionDao: SubscriptionDao,
    private val settingsDataStore: SettingsDataStore,
    private val profileRepository: ProfileRepository,
    private val feedRepository: FeedRepository
) {
    private val refreshMutex = Mutex()

    private val _authProgress = MutableStateFlow<AuthProgressState>(AuthProgressState.Idle)
    val authProgress: StateFlow<AuthProgressState> = _authProgress.asStateFlow()

    val activeAccountIdFlow: Flow<String> = settingsDataStore.activeAccountIdFlow

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentAccountFlow: Flow<AccountProfile?> = activeAccountIdFlow.flatMapLatest { id ->
        accountDao.observeAccount(id).map { it?.toDomain() }
    }

    suspend fun ensureGuestAccountExists() {
        val existing = accountDao.getAccount(SettingsDataStore.GUEST_ACCOUNT_ID)
        if (existing == null) {
            accountDao.upsert(
                AccountEntity(
                    localAccountId = SettingsDataStore.GUEST_ACCOUNT_ID,
                    oauthSubject = null,
                    username = null,
                    displayName = "Guest",
                    avatarUrl = null,
                    coverUrl = null,
                    bio = null,
                    website = null,
                    profileUrl = null,
                    locale = null,
                    lastProfileSync = null,
                    guestAccount = true
                )
            )
        }
    }

    suspend fun activateGuestSession() {
        ensureGuestAccountExists()
        settingsDataStore.setActiveAccountId(SettingsDataStore.GUEST_ACCOUNT_ID)
        settingsDataStore.setOnboardingCompleted(true)
        _authProgress.value = AuthProgressState.Idle
    }

    fun startOAuthAuthorization(): String {
        val (authUrl, transaction) = oauthClient.createAuthorizationRequest()
        tokenStorage.savePendingTransaction(transaction)
        _authProgress.value = AuthProgressState.Authorizing
        return authUrl
    }

    suspend fun handleOAuthCallback(callbackUriString: String): AppResult<AccountProfile> {
        val pending = tokenStorage.getPendingTransaction()
        val codeResult = oauthClient.validateCallbackUri(callbackUriString, pending)
        // Consume single-use pending transaction immediately so callbacks cannot be replayed
        tokenStorage.clearPendingTransaction()

        val code = when (codeResult) {
            is AppResult.Failure -> {
                _authProgress.value = AuthProgressState.Error(codeResult.error)
                return codeResult
            }
            is AppResult.Success -> codeResult.value
        }

        val tx = pending!!
        val tokenResponse = when (val exchanged = oauthClient.exchangeAuthorizationCode(code, tx.codeVerifier)) {
            is AppResult.Failure -> {
                _authProgress.value = AuthProgressState.Error(exchanged.error)
                return exchanged
            }
            is AppResult.Success -> exchanged.value
        }

        // Validate ID token via JWKS RS256 if issued by OIDC provider
        var validatedSubject: String? = null
        var idName: String? = null
        var idUsername: String? = null
        if (!tokenResponse.idToken.isNullOrBlank()) {
            when (val idResult = oauthClient.validateIdTokenWithJwks(tokenResponse.idToken, tx.nonce)) {
                is AppResult.Failure -> {
                    _authProgress.value = AuthProgressState.Error(idResult.error)
                    return idResult
                }
                is AppResult.Success -> {
                    validatedSubject = idResult.value.subject
                    idName = idResult.value.name
                    idUsername = idResult.value.preferredUsername
                }
            }
        }

        // Retrieve UserInfo claims using Bearer token
        val userInfo = when (val infoResult = oauthClient.fetchUserInfo(tokenResponse.accessToken)) {
            is AppResult.Success -> infoResult.value
            is AppResult.Failure -> {
                if (validatedSubject == null) {
                    _authProgress.value = AuthProgressState.Error(infoResult.error)
                    return infoResult
                }
                null
            }
        }

        val stableSubject = validatedSubject ?: userInfo?.sub
            ?: return AppResult.Failure(AppError.OAuthInvalidIdToken)

        val now = System.currentTimeMillis()
        val expiresAt = now + (tokenResponse.expiresIn.coerceAtLeast(60L) * 1000L)

        tokenStorage.saveTokens(
            StoredOAuthTokens(
                subject = stableSubject,
                accessToken = tokenResponse.accessToken,
                refreshToken = tokenResponse.refreshToken,
                idToken = tokenResponse.idToken,
                tokenType = tokenResponse.tokenType,
                expiresAtEpochMillis = expiresAt,
                scope = tokenResponse.scope
            )
        )

        val username = userInfo?.preferredUsername ?: idUsername
        val enrichedCard = if (!username.isNullOrBlank()) {
            (profileRepository.fetchAndCachePublicProfile(username, forceRefresh = true) as? AppResult.Success)?.value
        } else {
            null
        }

        val localAccountId = "seus_$stableSubject"
        val accountEntity = AccountEntity(
            localAccountId = localAccountId,
            oauthSubject = stableSubject,
            username = enrichedCard?.username ?: username,
            displayName = enrichedCard?.displayName
                ?: userInfo?.name
                ?: idName
                ?: username
                ?: stableSubject,
            avatarUrl = enrichedCard?.avatarUrl ?: userInfo?.picture,
            coverUrl = enrichedCard?.coverUrl,
            bio = enrichedCard?.bio ?: userInfo?.bio,
            website = enrichedCard?.website ?: userInfo?.website,
            profileUrl = userInfo?.profile
                ?: username?.let { "https://s.eus/$it" },
            locale = userInfo?.locale,
            lastProfileSync = now,
            guestAccount = false
        )

        accountDao.upsert(accountEntity)
        settingsDataStore.setActiveAccountId(localAccountId)
        settingsDataStore.setOnboardingCompleted(true)

        val guestSubCount = subscriptionDao.getActiveCount(SettingsDataStore.GUEST_ACCOUNT_ID)
        _authProgress.value = if (guestSubCount > 0) {
            AuthProgressState.PromptGuestImport(guestSubCount)
        } else {
            AuthProgressState.Idle
        }

        return AppResult.Success(accountEntity.toDomain())
    }

    suspend fun getValidAccessToken(): String? = refreshMutex.withLock {
        val current = tokenStorage.getTokens() ?: return@withLock null
        val now = System.currentTimeMillis()
        if (now + 30_000L < current.expiresAtEpochMillis) {
            return@withLock current.accessToken
        }

        val refreshToken = current.refreshToken ?: return@withLock null
        return@withLock when (val refreshed = oauthClient.refreshAccessToken(refreshToken)) {
            is AppResult.Success -> {
                val resp = refreshed.value
                val updated = current.copy(
                    accessToken = resp.accessToken,
                    refreshToken = resp.refreshToken ?: current.refreshToken,
                    idToken = resp.idToken ?: current.idToken,
                    expiresAtEpochMillis = System.currentTimeMillis() + (resp.expiresIn.coerceAtLeast(60L) * 1000L)
                )
                tokenStorage.saveTokens(updated)
                updated.accessToken
            }
            is AppResult.Failure -> null
        }
    }

    suspend fun refreshAuthenticatedProfile(): AppResult<AccountProfile> {
        val activeId = settingsDataStore.getActiveAccountId()
        val account = accountDao.getAccount(activeId) ?: return AppResult.Failure(AppError.NotFound)
        if (account.guestAccount) return AppResult.Success(account.toDomain())

        val token = getValidAccessToken()
        val userInfo = if (token != null) {
            (oauthClient.fetchUserInfo(token) as? AppResult.Success)?.value
        } else {
            null
        }

        val targetUsername = userInfo?.preferredUsername ?: account.username
        val enrichedCard = if (!targetUsername.isNullOrBlank()) {
            (profileRepository.fetchAndCachePublicProfile(targetUsername, forceRefresh = true) as? AppResult.Success)?.value
        } else {
            null
        }

        val updated = account.copy(
            username = enrichedCard?.username ?: userInfo?.preferredUsername ?: account.username,
            displayName = enrichedCard?.displayName ?: userInfo?.name ?: account.displayName,
            avatarUrl = enrichedCard?.avatarUrl ?: userInfo?.picture ?: account.avatarUrl,
            coverUrl = enrichedCard?.coverUrl ?: account.coverUrl,
            bio = enrichedCard?.bio ?: userInfo?.bio ?: account.bio,
            website = enrichedCard?.website ?: userInfo?.website ?: account.website,
            profileUrl = userInfo?.profile ?: account.profileUrl,
            locale = userInfo?.locale ?: account.locale,
            lastProfileSync = System.currentTimeMillis()
        )
        accountDao.upsert(updated)
        return AppResult.Success(updated.toDomain())
    }

    suspend fun confirmGuestImport() {
        val activeId = settingsDataStore.getActiveAccountId()
        feedRepository.importGuestSubscriptions(activeId)
        _authProgress.value = AuthProgressState.Idle
    }

    fun dismissAuthProgress() {
        _authProgress.value = AuthProgressState.Idle
    }

    suspend fun signOut(clearLocalCachedData: Boolean) {
        val activeId = settingsDataStore.getActiveAccountId()
        val tokens = tokenStorage.getTokens()
        if (tokens != null) {
            tokens.refreshToken?.let { oauthClient.revokeToken(it) }
            oauthClient.revokeToken(tokens.accessToken)
        }
        tokenStorage.clearTokens()
        tokenStorage.clearPendingTransaction()

        if (clearLocalCachedData && activeId != SettingsDataStore.GUEST_ACCOUNT_ID) {
            feedRepository.clearCachedPublications(activeId)
            feedRepository.clearNotificationHistory(activeId)
            subscriptionDao.deleteAllForAccount(activeId)
            accountDao.deleteById(activeId)
        }

        ensureGuestAccountExists()
        settingsDataStore.setActiveAccountId(SettingsDataStore.GUEST_ACCOUNT_ID)
        _authProgress.value = AuthProgressState.Idle
    }

    private fun AccountEntity.toDomain(): AccountProfile = AccountProfile(
        localAccountId = localAccountId,
        oauthSubject = oauthSubject,
        username = username,
        displayName = displayName,
        avatarUrl = avatarUrl,
        coverUrl = coverUrl,
        bio = bio,
        website = website,
        profileUrl = profileUrl,
        locale = locale,
        isGuest = guestAccount
    )
}
