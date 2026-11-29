package kg.fs.veylo.rss.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.RssIdeApplication
import kg.fs.veylo.rss.auth.AuthProgressState
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.BrowserHelper
import kg.fs.veylo.rss.core.utils.LocaleHelper
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.remote.translation.TranslatedPublicationState
import kg.fs.veylo.rss.data.repository.SyncRunSummary
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.AppLanguage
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
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kg.fs.veylo.rss.sync.WorkStateCode
import kg.fs.veylo.rss.ui.screens.diagnostics.ApiDiagStatus
import kg.fs.veylo.rss.ui.screens.diagnostics.DiagnosticsSnapshot
import kg.fs.veylo.rss.ui.screens.explore.ExploreController
import kg.fs.veylo.rss.update.domain.ApkDownloadState
import kg.fs.veylo.rss.update.domain.UpdateEvaluation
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostTranslationUiState(
    val isTranslating: Boolean = false,
    val translated: TranslatedPublicationState? = null,
    val showTranslated: Boolean = false,
    val error: AppError? = null
)

data class TextTranslationUiState(
    val isTranslating: Boolean = false,
    val translatedText: String? = null,
    val showTranslated: Boolean = false,
    val error: AppError? = null
)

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
    private val seusExploreClient = container.seusExploreClient
    private val ownPostsCache = container.ownPostsCache
    private val translationClient = container.translationClient
    private val updateRepository = container.updateRepository
    private val localDataExporter = container.localDataExporter

    val updateEvaluation: StateFlow<UpdateEvaluation> = updateRepository.evaluation
    val apkDownloadState: StateFlow<ApkDownloadState> = updateRepository.downloadState

    val exploreController = ExploreController(
        scope = viewModelScope,
        profileRepository = profileRepository,
        feedRepository = feedRepository,
        mcpSearchClient = container.mcpSearchClient,
        seusExploreClient = seusExploreClient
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

    private val _ownProfilePublications = MutableStateFlow<List<FeedPublication>>(emptyList())
    val ownProfilePublications: StateFlow<List<FeedPublication>> = _ownProfilePublications.asStateFlow()

    private val _isLoadingOwnPosts = MutableStateFlow(false)
    val isLoadingOwnPosts: StateFlow<Boolean> = _isLoadingOwnPosts.asStateFlow()

    private val _ownPostsError = MutableStateFlow<AppError?>(null)
    val ownPostsError: StateFlow<AppError?> = _ownPostsError.asStateFlow()

    private val _remotePublications = MutableStateFlow<Map<String, FeedPublication>>(emptyMap())

    private val _postTranslations = MutableStateFlow<Map<String, PostTranslationUiState>>(emptyMap())
    val postTranslations: StateFlow<Map<String, PostTranslationUiState>> = _postTranslations.asStateFlow()

    private val _textTranslations = MutableStateFlow<Map<String, TextTranslationUiState>>(emptyMap())
    val textTranslations: StateFlow<Map<String, TextTranslationUiState>> = _textTranslations.asStateFlow()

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

    private val _searchApiDiagStatus = MutableStateFlow(ApiDiagStatus.NOT_TESTED)
    private val _searchApiErrorCode = MutableStateFlow<String?>(null)
    private val _profileApiDiagStatus = MutableStateFlow(ApiDiagStatus.NOT_TESTED)
    private val _profileApiErrorCode = MutableStateFlow<String?>(null)
    private val _isCheckingApis = MutableStateFlow(false)
    private val _isSyncingDiagnostics = MutableStateFlow(false)
    private val _notifPermissionSignal = MutableStateFlow(0)

    private var lastLoadedOwnUsername: String? = null

    private data class LocalDiagPart(
        val subscriptionCount: Int,
        val cachedPublicationCount: Int,
        val lastSyncTimestamp: Long?,
        val lastSuccessfulSyncTimestamp: Long?,
        val workStateCode: WorkStateCode,
        val lastNotifStatus: String?
    )

    private data class RemoteDiagPart(
        val lastSafeError: String?,
        val searchApiStatus: ApiDiagStatus,
        val searchApiErrorCode: String?,
        val profileApiStatus: ApiDiagStatus,
        val profileApiErrorCode: String?,
        val isCheckingApis: Boolean,
        val isSyncingNow: Boolean
    )

    private val localDiagFlow: Flow<LocalDiagPart> = combine(
        activeSubscriptionCount,
        totalCachedCount,
        settingsDataStore.lastSyncTimestampFlow,
        settingsDataStore.lastSuccessfulSyncTimestampFlow,
        syncScheduler.observeWorkStateCode(),
        settingsDataStore.lastNotifDeliveryStatusFlow
    ) { values ->
        LocalDiagPart(
            subscriptionCount = values[0] as Int,
            cachedPublicationCount = values[1] as Int,
            lastSyncTimestamp = values[2] as Long?,
            lastSuccessfulSyncTimestamp = values[3] as Long?,
            workStateCode = values[4] as WorkStateCode,
            lastNotifStatus = values[5] as String?
        )
    }

    private val remoteDiagFlow: Flow<RemoteDiagPart> = combine(
        settingsDataStore.lastSafeErrorFlow,
        _searchApiDiagStatus,
        _searchApiErrorCode,
        _profileApiDiagStatus,
        _profileApiErrorCode,
        _isCheckingApis,
        _isSyncingDiagnostics
    ) { values ->
        RemoteDiagPart(
            lastSafeError = values[0] as String?,
            searchApiStatus = values[1] as ApiDiagStatus,
            searchApiErrorCode = values[2] as String?,
            profileApiStatus = values[3] as ApiDiagStatus,
            profileApiErrorCode = values[4] as String?,
            isCheckingApis = values[5] as Boolean,
            isSyncingNow = values[6] as Boolean
        )
    }

    val diagnosticsSnapshot: StateFlow<DiagnosticsSnapshot> = combine(
        localDiagFlow,
        remoteDiagFlow,
        _notifPermissionSignal
    ) { local, remote, _ ->
        DiagnosticsSnapshot(
            subscriptionCount = local.subscriptionCount,
            cachedPublicationCount = local.cachedPublicationCount,
            lastSyncTimestamp = local.lastSyncTimestamp,
            lastSuccessfulSyncTimestamp = local.lastSuccessfulSyncTimestamp,
            workStateCode = local.workStateCode,
            notificationPermissionGranted = notificationManager.hasNotificationPermission(),
            appNotificationsEnabled = notificationManager.areAppNotificationsEnabled(),
            postsChannelEnabled = notificationManager.isPostsChannelEnabled(),
            lastNotificationDeliveryStatus = local.lastNotifStatus,
            lastSafeError = remote.lastSafeError,
            searchApiStatus = remote.searchApiStatus,
            searchApiErrorCode = remote.searchApiErrorCode,
            profileApiStatus = remote.profileApiStatus,
            profileApiErrorCode = remote.profileApiErrorCode,
            isCheckingApis = remote.isCheckingApis,
            isSyncingNow = remote.isSyncingNow
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DiagnosticsSnapshot()
    )

    init {
        viewModelScope.launch {
            activeAccountId.collect { id ->
                exploreController.bindAccount(id)
            }
        }
        viewModelScope.launch {
            currentAccount.collect { acc ->
                val uname = acc?.takeIf { !it.isGuest }?.username?.trim()?.lowercase()
                if (uname.isNullOrBlank()) {
                    lastLoadedOwnUsername = null
                    _ownProfilePublications.value = emptyList()
                    _ownPostsError.value = null
                } else if (uname != lastLoadedOwnUsername) {
                    lastLoadedOwnUsername = uname
                    val cached = ownPostsCache.load(uname)
                    if (cached.isNotEmpty()) {
                        _ownProfilePublications.value = cached
                        registerRemotePublications(cached)
                    }
                    refreshOwnProfilePosts(force = true)
                }
            }
        }
        viewModelScope.launch {
            updateRepository.checkForUpdates(force = false)
        }
    }

    private fun localizedContext(): Context = LocaleHelper.localizedApplicationContext(getApplication())

    fun refreshNotificationSystemState() {
        notificationManager.ensureChannelsCreated()
        _notifPermissionSignal.update { it + 1 }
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
            val uname = currentAccount.value?.username
            authRepository.signOut(clearLocalCache)
            if (clearLocalCache && !uname.isNullOrBlank()) {
                ownPostsCache.clear(uname)
            }
            _ownProfilePublications.value = emptyList()
            lastLoadedOwnUsername = null
        }
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            _feedSyncError.value = null
            val summary = feedRepository.syncAllActiveSubscriptions(
                accountId = activeAccountId.value,
                allowNotifications = true
            )
            _feedSyncError.value = summary.lastError
            _isRefreshingFeed.value = false
        }
    }

    fun refreshSingleSubscription(subscriptionId: Long) {
        viewModelScope.launch {
            feedRepository.syncSingleSubscription(subscriptionId, allowNotifications = true)
        }
    }

    fun toggleSubscriptionNotifications(subscriptionId: Long, enabled: Boolean) {
        viewModelScope.launch {
            feedRepository.setSubscriptionNotifications(subscriptionId, enabled)
            if (enabled) maybeRequestNotificationPermissionContextually(forceIfDenied = true)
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
                    maybeRequestNotificationPermissionContextually(forceIfDenied = false)
                }
                is AppResult.Failure -> {
                    _isAddingManualSub.value = false
                    _manualSubError.value = res.error
                }
            }
        }
    }

    fun maybeRequestNotificationPermissionContextually(forceIfDenied: Boolean = false) {
        viewModelScope.launch {
            if (!notificationManager.hasNotificationPermission()) {
                val alreadyShown = settingsDataStore.hasShownNotificationRationale()
                if (forceIfDenied || !alreadyShown) {
                    settingsDataStore.markNotificationRationaleShown()
                    _showNotificationRationale.value = true
                }
            }
        }
    }

    fun requestNotificationPermissionPromptNow() {
        _showNotificationRationale.value = true
    }

    fun dismissNotificationRationale() {
        _showNotificationRationale.value = false
    }

    fun setPublicationRead(publicationId: String, read: Boolean) {
        viewModelScope.launch {
            val acc = activeAccountId.value
            feedRepository.setPublicationRead(acc, publicationId, read)
            if (read) {
                feedRepository.markNotificationReadByPublication(acc, publicationId)
            }
        }
    }

    fun observePublicationDetail(publicationId: String): Flow<FeedPublication?> {
        val dbFlow = activeAccountId.flatMapLatest { id ->
            feedRepository.observePublicationDetail(id, publicationId)
        }
        return combine(dbFlow, _remotePublications) { local, remoteMap ->
            local ?: remoteMap[publicationId]
        }
    }

    fun registerRemotePublications(pubs: List<FeedPublication>) {
        if (pubs.isEmpty()) return
        _remotePublications.update { map ->
            val next = map.toMutableMap()
            pubs.forEach { next[it.publicationId] = it }
            next
        }
    }

    fun openDirectPublicationPreview(publication: FeedPublication, onReady: (String) -> Unit) {
        registerRemotePublications(listOf(publication))
        onReady(publication.publicationId)
    }

    fun resolveAndOpenRemotePost(
        postIdOrUrl: String,
        onReady: (String) -> Unit,
        onError: (AppError) -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val res = seusExploreClient.fetchPostDetail(postIdOrUrl)) {
                is AppResult.Success -> {
                    val enriched = res.value
                    registerRemotePublications(listOf(enriched))
                    onReady(enriched.publicationId)
                }
                is AppResult.Failure -> {
                    onError(res.error)
                    val ctx = localizedContext()
                    _snackbarEvents.emit(ctx.getString(R.string.explore_post_load_error))
                }
            }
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
                maybeRequestNotificationPermissionContextually(forceIfDenied = false)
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
            refreshOwnProfilePosts(force = true)
        }
    }

    fun refreshOwnProfilePosts(force: Boolean = true) {
        val acc = currentAccount.value
        val uname = acc?.takeIf { !it.isGuest }?.username?.trim()?.lowercase() ?: return
        if (_isLoadingOwnPosts.value && !force) return

        viewModelScope.launch {
            _isLoadingOwnPosts.value = true
            _ownPostsError.value = null
            when (val res = feedRepository.fetchPublicRssPreview(uname, ownEnrichedProfile.value)) {
                is AppResult.Success -> {
                    _ownProfilePublications.value = res.value
                    ownPostsCache.save(uname, res.value)
                    registerRemotePublications(res.value)
                    _ownPostsError.value = null
                }
                is AppResult.Failure -> {
                    _ownPostsError.value = res.error
                }
            }
            _isLoadingOwnPosts.value = false
        }
    }

    fun togglePublicationTranslation(publication: FeedPublication) {
        val current = _postTranslations.value[publication.publicationId]
        if (current?.translated != null) {
            _postTranslations.update { map ->
                map + (publication.publicationId to current.copy(showTranslated = !current.showTranslated, error = null))
            }
            return
        }
        if (current?.isTranslating == true) return

        _postTranslations.update { map ->
            map + (publication.publicationId to PostTranslationUiState(isTranslating = true))
        }

        viewModelScope.launch {
            val targetLang = settings.value.appLanguage
            val res = translationClient.translatePublicationContent(
                title = publication.title,
                summary = publication.summary,
                blocks = publication.blocks,
                targetLanguage = targetLang
            )
            when (res) {
                is AppResult.Success -> {
                    _postTranslations.update { map ->
                        map + (publication.publicationId to PostTranslationUiState(
                            isTranslating = false,
                            translated = res.value,
                            showTranslated = true,
                            error = null
                        ))
                    }
                }
                is AppResult.Failure -> {
                    _postTranslations.update { map ->
                        map + (publication.publicationId to PostTranslationUiState(
                            isTranslating = false,
                            translated = null,
                            showTranslated = false,
                            error = res.error
                        ))
                    }
                    _snackbarEvents.emit(localizedContext().getString(R.string.translation_error))
                }
            }
        }
    }

    fun toggleTextTranslation(key: String, sourceText: String) {
        val clean = sourceText.trim()
        if (clean.isEmpty()) return
        val current = _textTranslations.value[key]
        if (current?.translatedText != null) {
            _textTranslations.update { map ->
                map + (key to current.copy(showTranslated = !current.showTranslated, error = null))
            }
            return
        }
        if (current?.isTranslating == true) return

        _textTranslations.update { map ->
            map + (key to TextTranslationUiState(isTranslating = true))
        }

        viewModelScope.launch {
            val targetLang = settings.value.appLanguage
            when (val res = translationClient.translateText(clean, targetLang)) {
                is AppResult.Success -> {
                    _textTranslations.update { map ->
                        map + (key to TextTranslationUiState(
                            isTranslating = false,
                            translatedText = res.value,
                            showTranslated = true,
                            error = null
                        ))
                    }
                }
                is AppResult.Failure -> {
                    _textTranslations.update { map ->
                        map + (key to TextTranslationUiState(
                            isTranslating = false,
                            translatedText = null,
                            showTranslated = false,
                            error = res.error
                        ))
                    }
                    _snackbarEvents.emit(localizedContext().getString(R.string.translation_error))
                }
            }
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

    fun sendTestNotification() {
        refreshNotificationSystemState()
        val locCtx = localizedContext()
        val errorCode = notificationManager.sendTestNotification()
        val message = when (errorCode) {
            null -> locCtx.getString(R.string.notifications_test_sent)
            RssNotificationManager.BLOCK_PERMISSION_DENIED -> locCtx.getString(R.string.diag_delivery_perm_denied)
            RssNotificationManager.BLOCK_APP_DISABLED -> locCtx.getString(R.string.diag_delivery_app_disabled)
            RssNotificationManager.BLOCK_CHANNEL_MUTED -> locCtx.getString(R.string.diag_delivery_channel_muted)
            else -> locCtx.getString(R.string.diag_delivery_failed)
        }
        viewModelScope.launch { _snackbarEvents.emit(message) }
        if (errorCode == RssNotificationManager.BLOCK_PERMISSION_DENIED) {
            requestNotificationPermissionPromptNow()
        }
    }

    fun runManualSyncDiagnostics() {
        if (_isSyncingDiagnostics.value) return
        viewModelScope.launch {
            _isSyncingDiagnostics.value = true
            val summary: SyncRunSummary = feedRepository.syncAllActiveSubscriptions(
                accountId = activeAccountId.value,
                allowNotifications = true
            )
            refreshNotificationSystemState()
            _isSyncingDiagnostics.value = false
            val locCtx = localizedContext()
            val msg = if (summary.lastError != null && summary.syncedSubscriptions == 0) {
                locCtx.getString(R.string.diag_sync_result_error)
            } else {
                locCtx.getString(
                    R.string.diag_sync_result_ok,
                    summary.syncedSubscriptions,
                    summary.newPublicationsCount
                )
            }
            _snackbarEvents.emit(msg)
        }
    }

    // Settings & localization mutations
    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsDataStore.setAppLanguage(language)
            notificationManager.ensureChannelsCreated()
            // Clear stale in-memory translated views so the newly selected target language applies cleanly
            _postTranslations.value = emptyMap()
            _textTranslations.value = emptyMap()
        }
    }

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
        settingsDataStore.setLastScheduledInterval(interval)
        syncScheduler.applySchedule(interval, forceUpdate = true)
    }
    fun setCacheRetention(retention: CacheRetention) = viewModelScope.launch { settingsDataStore.setCacheRetention(retention) }
    fun setAutoLoadImages(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoLoadImages(enabled) }
    fun setWifiOnlyMedia(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setWifiOnlyMedia(enabled) }
    fun setGlobalNotifications(enabled: Boolean) = viewModelScope.launch {
        settingsDataStore.setGlobalNotifications(enabled)
        if (enabled) maybeRequestNotificationPermissionContextually(forceIfDenied = true)
    }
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
            refreshNotificationSystemState()
            val mcpRes = container.mcpSearchClient.searchUsers("ilove", limit = 1)
            when (mcpRes) {
                is AppResult.Success -> {
                    _searchApiDiagStatus.value = ApiDiagStatus.OK
                    _searchApiErrorCode.value = null
                }
                is AppResult.Failure -> {
                    _searchApiDiagStatus.value = ApiDiagStatus.ERROR
                    _searchApiErrorCode.value = mcpRes.error.code
                }
            }

            val cardRes = container.userCardClient.fetchUserCard("ilove")
            when (cardRes) {
                is AppResult.Success -> {
                    _profileApiDiagStatus.value = ApiDiagStatus.OK
                    _profileApiErrorCode.value = null
                }
                is AppResult.Failure -> {
                    _profileApiDiagStatus.value = ApiDiagStatus.ERROR
                    _profileApiErrorCode.value = cardRes.error.code
                }
            }
            _isCheckingApis.value = false
        }
    }

    // --- Veylo Update & Version Control ---
    fun checkForUpdates(force: Boolean = true) {
        viewModelScope.launch {
            updateRepository.checkForUpdates(force = force)
        }
    }

    fun checkForUpdatesIfCacheExpired() {
        viewModelScope.launch {
            updateRepository.checkForUpdates(force = false)
        }
    }

    fun dismissOptionalUpdateForLater() {
        val tag = updateEvaluation.value.latestRelease?.tagName ?: return
        updateRepository.dismissOptionalUpdateForLater(tag)
    }

    fun setAutoCheckOptionalUpdates(enabled: Boolean) {
        updateRepository.setAutoCheckOptionalUpdates(enabled)
    }

    fun startUpdateDownload(context: Context) {
        updateRepository.startApkDownloadAndVerification(viewModelScope, context)
    }

    fun cancelUpdateDownload() {
        updateRepository.cancelActiveDownload()
    }

    fun requestUnknownAppSourcesPermission(context: Context) {
        updateRepository.requestInstallUnknownAppsPermission(context)
    }

    fun retryPendingUpdateInstallIfPermitted(context: Context) {
        updateRepository.retryInstallDownloadedApkIfPermitted(context)
    }

    fun dismissDownloadModal() {
        updateRepository.resetDownloadState()
    }

    fun exportLocalData(context: Context) {
        viewModelScope.launch {
            val exported = localDataExporter.exportAndShare(context, activeAccountId.value)
            if (!exported) {
                _snackbarEvents.emit(localizedContext().getString(R.string.update_export_error))
            }
        }
    }
}
