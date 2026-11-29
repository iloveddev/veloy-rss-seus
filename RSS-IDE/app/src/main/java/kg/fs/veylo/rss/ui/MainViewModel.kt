package kg.fs.veylo.rss.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kg.fs.veylo.rss.RssIdeApplication
import kg.fs.veylo.rss.auth.AuthProgressState
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.BrowserHelper
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.CacheRetention
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.GlassIntensity
import kg.fs.veylo.rss.domain.NotificationItem
import kg.fs.veylo.rss.domain.PublicProfile
import kg.fs.veylo.rss.domain.SubscriptionItem
import kg.fs.veylo.rss.domain.SyncInterval
import kg.fs.veylo.rss.domain.TextSizePreset
import kg.fs.veylo.rss.domain.ThemeMode
import kg.fs.veylo.rss.domain.UserSettings
import kg.fs.veylo.rss.ui.screens.diagnostics.DiagnosticsSnapshot
import kg.fs.veylo.rss.ui.screens.explore.ExploreController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as RssIdeApplication).container
    private val settingsDataStore = container.settingsDataStore
    private val authRepository = container.authRepository
    private val feedRepository = container.feedRepository
    private val profileRepository = container.profileRepository
    private val syncScheduler = container.syncScheduler
    private val notificationManager = container.notificationManager
    private val networkMonitor = container.networkMonitor

    val exploreController = ExploreController(
        scope = viewModelScope,
        profileRepository = profileRepository,
        feedRepository = feedRepository
    )

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val activeAccountId: StateFlow<String> = settingsDataStore.activeAccountIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsDataStore.GUEST_ACCOUNT_ID)

    val currentAccount: StateFlow<AccountProfile?> = authRepository.currentAccountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val authProgress: StateFlow<AuthProgressState> = authRepository.authProgress

    val feedPublications: StateFlow<List<FeedPublication>> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeActiveFeed(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionItem>> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeSubscriptions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeNotifications(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationCount: StateFlow<Int> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeUnreadNotificationCount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeSubscriptionCount: StateFlow<Int> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeActiveSubscriptionCount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalCachedCount: StateFlow<Int> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeTotalCachedCount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadPublicationCount: StateFlow<Int> = activeAccountId
        .flatMapLatest { id -> feedRepository.observeUnreadCount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val ownEnrichedProfile: StateFlow<PublicProfile?> = currentAccount
        .flatMapLatest { acc ->
            val uname = acc?.username
            if (acc != null && !acc.isGuest && !uname.isNullOrBlank()) {
                profileRepository.observePublicProfile(uname)
            } else {
                flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _isRefreshingProfile = MutableStateFlow(false)
    val isRefreshingProfile: StateFlow<Boolean> = _isRefreshingProfile.asStateFlow()

    private val _feedSyncError = MutableStateFlow<AppError?>(null)
    val feedSyncError: StateFlow<AppError?> = _feedSyncError.asStateFlow()

    private val _showManualSubDialog = MutableStateFlow(false)
    val showManualSubDialog: StateFlow<Boolean> = _showManualSubDialog.asStateFlow()

    private val _isAddingManualSub = MutableStateFlow(false)
    val isAddingManualSub: StateFlow<Boolean> = _isAddingManualSub.asStateFlow()

    private val _manualSubError = MutableStateFlow<AppError?>(null)
    val manualSubError: StateFlow<AppError?> = _manualSubError.asStateFlow()

    private val _showNotificationRationale = MutableStateFlow(false)
    val showNotificationRationale: StateFlow<Boolean> = _showNotificationRationale.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _searchApiDiagStatus = MutableStateFlow("Not tested")
    private val _profileApiDiagStatus = MutableStateFlow("Not tested")
    private val _isCheckingApis = MutableStateFlow(false)

    private data class LocalDiagPart(
        val subscriptionCount: Int,
        val cachedPublicationCount: Int,
        val lastSyncTimestamp: Long?,
        val workManagerStatus: String
    )

    private data class RemoteDiagPart(
        val lastSafeError: String?,
        val searchApiStatus: String,
        val profileApiStatus: String,
        val isCheckingApis: Boolean
    )

    private val localDiagFlow: Flow<LocalDiagPart> = combine(
        activeSubscriptionCount,
        totalCachedCount,
        settingsDataStore.lastSyncTimestampFlow,
        syncScheduler.observeWorkStatus()
    ) { subCount, cachedCount, lastSync, workStatus ->
        LocalDiagPart(subCount, cachedCount, lastSync, workStatus)
    }

    private val remoteDiagFlow: Flow<RemoteDiagPart> = combine(
        settingsDataStore.lastSafeErrorFlow,
        _searchApiDiagStatus,
        _profileApiDiagStatus,
        _isCheckingApis
    ) { lastError, searchStatus, cardStatus, checking ->
        RemoteDiagPart(lastError, searchStatus, cardStatus, checking)
    }

    val diagnosticsSnapshot: StateFlow<DiagnosticsSnapshot> = combine(
        localDiagFlow,
        remoteDiagFlow
    ) { local, remote ->
        DiagnosticsSnapshot(
            subscriptionCount = local.subscriptionCount,
            cachedPublicationCount = local.cachedPublicationCount,
            lastSyncTimestamp = local.lastSyncTimestamp,
            workManagerStatus = local.workManagerStatus,
            notificationPermissionGranted = notificationManager.hasNotificationPermission(),
            lastSafeError = remote.lastSafeError,
            searchApiStatus = remote.searchApiStatus,
            profileApiStatus = remote.profileApiStatus,
            isCheckingApis = remote.isCheckingApis
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DiagnosticsSnapshot(0, 0, null, "Not scheduled", false, null, "Not tested", "Not tested", false)
    )

    init {
        viewModelScope.launch {
            activeAccountId.collect { id ->
                exploreController.bindAccount(id)
            }
        }
    }

    fun allowNetworkImages(): Boolean {
        val s = settings.value
        return s.autoLoadImages && (!s.wifiOnlyMedia || networkMonitor.isOnUnmeteredWifi())
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            authRepository.activateGuestSession()
        }
    }

    fun startOAuth(context: Context) {
        val url = authRepository.startOAuthAuthorization()
        BrowserHelper.openOAuthAuthorization(context, Uri.parse(url))
    }

    fun handleOAuthCallbackUri(uri: Uri) {
        val raw = uri.toString()
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals(NetworkConfig.OAUTH_REDIRECT_HOST, ignoreCase = true) ||
            uri.path != NetworkConfig.OAUTH_REDIRECT_PATH
        ) {
            return
        }
        viewModelScope.launch {
            runCatching { authRepository.handleOAuthCallback(raw) }
        }
    }

    fun handlePastedOAuthCallback(rawInput: String): Boolean {
        val candidate = rawInput.trim()
        val uri = runCatching { Uri.parse(candidate) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals(NetworkConfig.OAUTH_REDIRECT_HOST, ignoreCase = true) ||
            uri.path != NetworkConfig.OAUTH_REDIRECT_PATH
        ) {
            return false
        }
        viewModelScope.launch {
            runCatching { authRepository.handleOAuthCallback(uri.toString()) }
        }
        return true
    }

    fun confirmGuestImport() {
        viewModelScope.launch { authRepository.confirmGuestImport() }
    }

    fun dismissAuthPrompt() {
        authRepository.dismissAuthProgress()
    }

    fun signOut(clearLocalCache: Boolean) {
        viewModelScope.launch {
            authRepository.signOut(clearLocalCache)
        }
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            _feedSyncError.value = null
            val summary = feedRepository.syncAllActiveSubscriptions(
                accountId = activeAccountId.value,
                allowNotifications = false
            )
            _feedSyncError.value = summary.lastError
            _isRefreshingFeed.value = false
        }
    }

    fun refreshSingleSubscription(subscriptionId: Long) {
        viewModelScope.launch {
            feedRepository.syncSingleSubscription(subscriptionId, allowNotifications = false)
        }
    }

    fun toggleSubscriptionNotifications(subscriptionId: Long, enabled: Boolean) {
        viewModelScope.launch {
            feedRepository.setSubscriptionNotifications(subscriptionId, enabled)
            if (enabled) maybeRequestNotificationPermissionContextually()
        }
    }

    fun unfollow(subscriptionId: Long, retainAsArchived: Boolean) {
        viewModelScope.launch {
            feedRepository.unfollow(subscriptionId, retainAsArchived)
        }
    }

    fun openManualSubscribeDialog() {
        _manualSubError.value = null
        _showManualSubDialog.value = true
    }

    fun closeManualSubscribeDialog() {
        _showManualSubDialog.value = false
        _manualSubError.value = null
    }

    fun submitManualSubscription(rawInput: String, successLabelTemplate: (String) -> String) {
        viewModelScope.launch {
            _isAddingManualSub.value = true
            _manualSubError.value = null
            val res = try {
                feedRepository.subscribe(activeAccountId.value, rawInput)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Failure(AppError.Unknown(t.message))
            }
            when (res) {
                is AppResult.Success -> {
                    _isAddingManualSub.value = false
                    _showManualSubDialog.value = false
                    _snackbarEvents.emit(successLabelTemplate(res.value.username))
                    maybeRequestNotificationPermissionContextually()
                }
                is AppResult.Failure -> {
                    _isAddingManualSub.value = false
                    _manualSubError.value = res.error
                }
            }
        }
    }

    fun maybeRequestNotificationPermissionContextually() {
        viewModelScope.launch {
            if (!notificationManager.hasNotificationPermission() &&
                !settingsDataStore.hasShownNotificationRationale()
            ) {
                settingsDataStore.markNotificationRationaleShown()
                _showNotificationRationale.value = true
            }
        }
    }

    fun dismissNotificationRationale() {
        _showNotificationRationale.value = false
    }

    fun setPublicationRead(publicationId: String, read: Boolean) {
        viewModelScope.launch {
            feedRepository.setPublicationRead(activeAccountId.value, publicationId, read)
        }
    }

    fun observePublicationDetail(publicationId: String): Flow<FeedPublication?> {
        return activeAccountId.flatMapLatest { id ->
            feedRepository.observePublicationDetail(id, publicationId)
        }
    }

    fun observePublicProfile(username: String): Flow<PublicProfile?> =
        profileRepository.observePublicProfile(username)

    fun observeUserCachedPublications(username: String): Flow<List<FeedPublication>> {
        return activeAccountId.flatMapLatest { id ->
            feedRepository.observeUserCachedPublications(id, username)
        }
    }

    fun refreshPublicProfile(
        username: String,
        force: Boolean = true,
        onComplete: (AppError?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = profileRepository.fetchAndCachePublicProfile(username, forceRefresh = force)
            onComplete((res as? AppResult.Failure)?.error)
        }
    }

    fun followUsername(username: String, onDone: (AppResult<SubscriptionItem>) -> Unit) {
        viewModelScope.launch {
            val res = try {
                feedRepository.subscribe(activeAccountId.value, username)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Failure(AppError.Unknown(t.message))
            }
            if (res is AppResult.Success) {
                maybeRequestNotificationPermissionContextually()
            }
            onDone(res)
        }
    }

    fun refreshOwnProfile() {
        if (_isRefreshingProfile.value) return
        viewModelScope.launch {
            _isRefreshingProfile.value = true
            authRepository.refreshAuthenticatedProfile()
            _isRefreshingProfile.value = false
        }
    }

    fun markNotificationRead(notificationId: Long) {
        viewModelScope.launch { feedRepository.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { feedRepository.markAllNotificationsRead(activeAccountId.value) }
    }

    fun clearNotificationHistory() {
        viewModelScope.launch { feedRepository.clearNotificationHistory(activeAccountId.value) }
    }

    fun emitSnackbar(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }

    // Settings mutations
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    fun setDynamicColors(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setDynamicColors(enabled) }
    fun setGlassEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setGlassEnabled(enabled) }
    fun setGlassIntensity(intensity: GlassIntensity) = viewModelScope.launch { settingsDataStore.setGlassIntensity(intensity) }
    fun setReducedAnimations(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setReducedAnimations(enabled) }
    fun setPerformanceMode(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setPerformanceMode(enabled) }
    fun setTextSizePreset(preset: TextSizePreset) = viewModelScope.launch { settingsDataStore.setTextSizePreset(preset) }
    fun setProfileEffectsEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setProfileEffectsEnabled(enabled) }
    fun setSyncInterval(interval: SyncInterval) = viewModelScope.launch {
        settingsDataStore.setSyncInterval(interval)
        syncScheduler.applySchedule(interval)
    }
    fun setCacheRetention(retention: CacheRetention) = viewModelScope.launch { settingsDataStore.setCacheRetention(retention) }
    fun setAutoLoadImages(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoLoadImages(enabled) }
    fun setWifiOnlyMedia(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setWifiOnlyMedia(enabled) }
    fun setGlobalNotifications(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setGlobalNotifications(enabled) }
    fun setNotificationPreviews(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setNotificationPreviews(enabled) }
    fun setNotificationGrouping(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setNotificationGrouping(enabled) }

    fun clearCachedPublications() = viewModelScope.launch {
        feedRepository.clearCachedPublications(activeAccountId.value)
    }

    fun clearImageCache() = viewModelScope.launch {
        container.imageLoader.memoryCache?.clear()
        container.imageLoader.diskCache?.clear()
    }

    fun runDiagnosticsApiChecks() {
        if (_isCheckingApis.value) return
        viewModelScope.launch {
            _isCheckingApis.value = true
            val mcpRes = container.mcpSearchClient.searchUsers("ilove", limit = 1)
            _searchApiDiagStatus.value = when (mcpRes) {
                is AppResult.Success -> "Reachable (HTTP 200)"
                is AppResult.Failure -> "Error: ${mcpRes.error.code}"
            }

            val cardRes = container.userCardClient.fetchUserCard("ilove")
            _profileApiDiagStatus.value = when (cardRes) {
                is AppResult.Success -> "Reachable (HTTP 200)"
                is AppResult.Failure -> "Error: ${cardRes.error.code}"
            }
            _isCheckingApis.value = false
        }
    }
}
