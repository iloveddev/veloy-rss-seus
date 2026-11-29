package kg.fs.veylo.rss.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.auth.AuthProgressState
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.BrowserHelper
import kg.fs.veylo.rss.core.utils.ShareHelper
import kg.fs.veylo.rss.ui.MainViewModel
import kg.fs.veylo.rss.ui.components.common.ManualSubscriptionDialog
import kg.fs.veylo.rss.ui.components.common.NotificationPermissionRationaleDialog
import kg.fs.veylo.rss.ui.components.common.PasteOAuthCallbackDialog
import kg.fs.veylo.rss.ui.components.common.localizedErrorMessage
import kg.fs.veylo.rss.ui.components.navigation.FloatingGlassBottomNav
import kg.fs.veylo.rss.ui.components.navigation.PrimaryDestination
import kg.fs.veylo.rss.ui.components.navigation.rememberBottomNavScrollState
import kg.fs.veylo.rss.ui.screens.diagnostics.DiagnosticsScreen
import kg.fs.veylo.rss.ui.screens.explore.ExploreScreen
import kg.fs.veylo.rss.ui.screens.feed.FeedScreen
import kg.fs.veylo.rss.ui.screens.following.FollowingScreen
import kg.fs.veylo.rss.ui.screens.notifications.NotificationsScreen
import kg.fs.veylo.rss.ui.screens.onboarding.OnboardingScreen
import kg.fs.veylo.rss.ui.screens.profile.OwnProfileScreen
import kg.fs.veylo.rss.ui.screens.profile.PublicProfileScreen
import kg.fs.veylo.rss.ui.screens.publication.PublicationDetailScreen
import kg.fs.veylo.rss.ui.screens.settings.SettingsScreen
import kg.fs.veylo.rss.ui.theme.LiquidGlassBackdrop
import kg.fs.veylo.rss.ui.theme.LiquidGlassDialog
import kg.fs.veylo.rss.ui.theme.SeusMotion
import kg.fs.veylo.rss.update.domain.ApkDownloadPhase
import kg.fs.veylo.rss.update.domain.UpdateStatus
import kg.fs.veylo.rss.update.ui.ApkDownloadModal
import kg.fs.veylo.rss.update.ui.ObsoleteVersionFullScreenGate
import kg.fs.veylo.rss.update.ui.OptionalUpdateModal

@Composable
fun RssIdeRoot(
    viewModel: MainViewModel,
    pendingPublicationId: String?,
    pendingOpenNotifications: Boolean,
    onConsumeDeepLink: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val authProgress by viewModel.authProgress.collectAsStateWithLifecycle()
    val feedPublications by viewModel.feedPublications.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val activeSubCount by viewModel.activeSubscriptionCount.collectAsStateWithLifecycle()
    val totalCachedCount by viewModel.totalCachedCount.collectAsStateWithLifecycle()
    val unreadPubCount by viewModel.unreadPublicationCount.collectAsStateWithLifecycle()
    val ownEnrichedProfile by viewModel.ownEnrichedProfile.collectAsStateWithLifecycle()
    val ownProfilePublications by viewModel.ownProfilePublications.collectAsStateWithLifecycle()
    val isLoadingOwnPosts by viewModel.isLoadingOwnPosts.collectAsStateWithLifecycle()
    val ownPostsError by viewModel.ownPostsError.collectAsStateWithLifecycle()
    val postTranslations by viewModel.postTranslations.collectAsStateWithLifecycle()
    val textTranslations by viewModel.textTranslations.collectAsStateWithLifecycle()
    val isRefreshingFeed by viewModel.isRefreshingFeed.collectAsStateWithLifecycle()
    val isRefreshingProfile by viewModel.isRefreshingProfile.collectAsStateWithLifecycle()
    val feedSyncError by viewModel.feedSyncError.collectAsStateWithLifecycle()
    val showManualSubDialog by viewModel.showManualSubDialog.collectAsStateWithLifecycle()
    val isAddingManualSub by viewModel.isAddingManualSub.collectAsStateWithLifecycle()
    val manualSubError by viewModel.manualSubError.collectAsStateWithLifecycle()
    val showNotifRationale by viewModel.showNotificationRationale.collectAsStateWithLifecycle()
    val exploreState by viewModel.exploreController.uiState.collectAsStateWithLifecycle()
    val diagnosticsSnapshot by viewModel.diagnosticsSnapshot.collectAsStateWithLifecycle()
    val updateEvaluation by viewModel.updateEvaluation.collectAsStateWithLifecycle()
    val apkDownloadState by viewModel.apkDownloadState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val bottomNavScrollState = rememberBottomNavScrollState()
    var showPasteCallbackDialog by remember { mutableStateOf(false) }

    val feedListState = rememberLazyListState()
    val exploreListState = rememberLazyListState()
    val followingListState = rememberLazyListState()

    val allowNetworkImages = viewModel.allowNetworkImages()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(settings.onboardingCompleted, pendingPublicationId, pendingOpenNotifications) {
        if (settings.onboardingCompleted) {
            if (!pendingPublicationId.isNullOrBlank()) {
                navController.navigate(AppRoutes.publicationDetail(pendingPublicationId))
                onConsumeDeepLink()
            } else if (pendingOpenNotifications) {
                navController.navigate(AppRoutes.NOTIFICATIONS)
                onConsumeDeepLink()
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val primaryDestination = PrimaryDestination.entries.firstOrNull { it.route == currentRoute }
    val showBottomBar = settings.onboardingCompleted && primaryDestination != null

    LaunchedEffect(currentRoute) {
        if (primaryDestination != null) {
            bottomNavScrollState.show()
        }
    }

    LaunchedEffect(settings.onboardingCompleted, currentRoute) {
        if (settings.onboardingCompleted && currentRoute == AppRoutes.ONBOARDING) {
            navController.navigate(AppRoutes.FEED) {
                popUpTo(AppRoutes.ONBOARDING) { inclusive = true }
            }
        }
    }

    val startDestination = if (settings.onboardingCompleted) AppRoutes.FEED else AppRoutes.ONBOARDING

    val navigateToPrimary: (PrimaryDestination) -> Unit = { dest ->
        bottomNavScrollState.show()
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var allowContinueWithoutCompatibleApk by remember(
        updateEvaluation.status,
        updateEvaluation.hasCompatibleResolveApk,
        updateEvaluation.checkedAtMillis
    ) {
        mutableStateOf(false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (showBottomBar) 92.dp else 14.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .nestedScroll(bottomNavScrollState.nestedScrollConnection)
            ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { fadeIn(animationSpec = tween(SeusMotion.DURATION_NORMAL, easing = SeusMotion.EaseOutExpo)) },
                exitTransition = { fadeOut(animationSpec = tween(SeusMotion.DURATION_FAST)) }
            ) {
                composable(AppRoutes.ONBOARDING) {
                    val authError = (authProgress as? AuthProgressState.Error)?.let {
                        localizedErrorMessage(it.error)
                    }
                    OnboardingScreen(
                        isAuthInProgress = authProgress is AuthProgressState.Authorizing,
                        authErrorMessage = authError,
                        onContinueWithSeus = { viewModel.startOAuth(context) },
                        onContinueAsGuest = {
                            viewModel.continueAsGuest()
                            navController.navigate(AppRoutes.FEED) {
                                popUpTo(AppRoutes.ONBOARDING) { inclusive = true }
                            }
                        },
                        onOpenAppLinkSettings = { BrowserHelper.openAppByDefaultSettings(context) },
                        onPasteCallbackUrl = { showPasteCallbackDialog = true },
                        onOpenPrivacy = {
                            BrowserHelper.openUrl(context, NetworkConfig.legalPrivacyUrl(settings.appLanguage))
                        },
                        onOpenTerms = {
                            BrowserHelper.openUrl(context, NetworkConfig.legalTermsUrl(settings.appLanguage))
                        },
                        onOpenConditions = {
                            BrowserHelper.openUrl(context, NetworkConfig.legalConditionsUrl(settings.appLanguage))
                        },
                        usesEnglishLegalFallback = settings.appLanguage.usesEnglishLegalFallback
                    )
                }

                composable(AppRoutes.FEED) {
                    FeedScreen(
                        publications = feedPublications,
                        currentAccount = currentAccount,
                        unreadNotificationsCount = unreadNotifCount,
                        isRefreshing = isRefreshingFeed,
                        isInitialLoading = false,
                        isOnline = isOnline,
                        allowNetworkImages = allowNetworkImages,
                        syncErrorMessage = feedSyncError?.let { localizedErrorMessage(it) },
                        postTranslations = postTranslations,
                        listState = feedListState,
                        onRefresh = { viewModel.refreshFeed() },
                        onOpenNotifications = { navController.navigate(AppRoutes.NOTIFICATIONS) },
                        onOpenProfileTab = { navigateToPrimary(PrimaryDestination.PROFILE) },
                        onOpenExploreTab = { navigateToPrimary(PrimaryDestination.EXPLORE) },
                        onOpenManualSubscribe = { viewModel.openManualSubscribeDialog() },
                        onOpenAuthorProfile = { uname ->
                            navController.navigate(AppRoutes.publicProfile(uname))
                        },
                        onOpenPublicationDetail = { pubId ->
                            navController.navigate(AppRoutes.publicationDetail(pubId))
                        },
                        onOpenOriginalUrl = { url -> BrowserHelper.openUrl(context, url) },
                        onSharePublication = { pub ->
                            ShareHelper.shareUrl(context, pub.canonicalUrl, pub.title)
                        },
                        onToggleTranslation = { pub -> viewModel.togglePublicationTranslation(pub) }
                    )
                }

                composable(AppRoutes.EXPLORE) {
                    val subscribedSuccess = stringResource(R.string.manual_sub_success, "%s")
                    ExploreScreen(
                        state = exploreState,
                        isOnline = isOnline,
                        allowNetworkImages = allowNetworkImages,
                        textTranslations = textTranslations,
                        listState = exploreListState,
                        onQueryChange = { viewModel.exploreController.onQueryChanged(it) },
                        onSubmitSearch = { viewModel.exploreController.submitSearchNow(it) },
                        onClearQuery = { viewModel.exploreController.clearQuery() },
                        onCategorySelected = { viewModel.exploreController.onCategorySelected(it) },
                        onRefreshExplore = { viewModel.exploreController.refreshExplore(force = true) },
                        onDeleteHistoryItem = { viewModel.exploreController.deleteHistoryQuery(it) },
                        onClearAllHistory = { viewModel.exploreController.clearAllHistory() },
                        onOpenManualSubscribe = { viewModel.openManualSubscribeDialog() },
                        onOpenPublicProfile = { uname ->
                            navController.navigate(AppRoutes.publicProfile(uname))
                        },
                        onOpenPostDetail = { postId ->
                            viewModel.resolveAndOpenRemotePost(
                                postIdOrUrl = postId,
                                onReady = { resolvedPubId ->
                                    navController.navigate(AppRoutes.publicationDetail(resolvedPubId))
                                }
                            )
                        },
                        onOpenExternalUrl = { url -> BrowserHelper.openUrl(context, url) },
                        onShareUrl = { url, title -> ShareHelper.shareUrl(context, url, title) },
                        onFollowUser = { uname, isGhost ->
                            viewModel.exploreController.followUser(uname, isGhost) {
                                viewModel.maybeRequestNotificationPermissionContextually()
                                viewModel.emitSnackbar(subscribedSuccess.replace("%s", uname))
                            }
                        },
                        onOpenFollowingTab = { navigateToPrimary(PrimaryDestination.FOLLOWING) },
                        onToggleTextTranslation = { key, rawText ->
                            viewModel.toggleTextTranslation(key, rawText)
                        }
                    )
                }

                composable(AppRoutes.FOLLOWING) {
                    val copiedText = stringResource(R.string.copied_to_clipboard)
                    FollowingScreen(
                        subscriptions = subscriptions,
                        isOnline = isOnline,
                        allowNetworkImages = allowNetworkImages,
                        listState = followingListState,
                        onAddManual = { viewModel.openManualSubscribeDialog() },
                        onExploreUsers = { navigateToPrimary(PrimaryDestination.EXPLORE) },
                        onOpenPublicProfile = { uname ->
                            navController.navigate(AppRoutes.publicProfile(uname))
                        },
                        onOpenOriginalProfile = { url -> BrowserHelper.openUrl(context, url) },
                        onToggleNotifications = { subId, enabled ->
                            viewModel.toggleSubscriptionNotifications(subId, enabled)
                        },
                        onRefreshSubscription = { subId ->
                            viewModel.refreshSingleSubscription(subId)
                        },
                        onCopyRssUrl = { url ->
                            ShareHelper.copyToClipboard(context, "RSS URL", url)
                            viewModel.emitSnackbar(copiedText)
                        },
                        onUnfollow = { subId, retain ->
                            viewModel.unfollow(subId, retain)
                        }
                    )
                }

                composable(AppRoutes.PROFILE) {
                    OwnProfileScreen(
                        account = currentAccount,
                        enrichedCard = ownEnrichedProfile,
                        ownPublications = ownProfilePublications,
                        isLoadingOwnPosts = isLoadingOwnPosts,
                        ownPostsErrorMessage = ownPostsError?.let { localizedErrorMessage(it) },
                        postTranslations = postTranslations,
                        textTranslations = textTranslations,
                        localSubscriptionsCount = activeSubCount,
                        cachedPublicationsCount = totalCachedCount,
                        unreadCount = unreadPubCount,
                        isRefreshing = isRefreshingProfile,
                        isOnline = isOnline,
                        allowNetworkImages = allowNetworkImages,
                        onRefreshProfile = { viewModel.refreshOwnProfile() },
                        onRefreshOwnPosts = { viewModel.refreshOwnProfilePosts(force = true) },
                        onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                        onSignIn = { viewModel.startOAuth(context) },
                        onSignOut = { wipe -> viewModel.signOut(wipe) },
                        onOpenUrl = { url -> BrowserHelper.openUrl(context, url) },
                        onShareProfile = { url -> ShareHelper.shareUrl(context, url) },
                        onOpenPublicationDetail = { pub ->
                            viewModel.openDirectPublicationPreview(pub) { resolvedPubId ->
                                navController.navigate(AppRoutes.publicationDetail(resolvedPubId))
                            }
                        },
                        onSharePublication = { pub -> ShareHelper.shareUrl(context, pub.canonicalUrl, pub.title) },
                        onTogglePostTranslation = { pub -> viewModel.togglePublicationTranslation(pub) },
                        onToggleBioTranslation = { key, bioText -> viewModel.toggleTextTranslation(key, bioText) }
                    )
                }

                composable(
                    route = AppRoutes.PUBLIC_PROFILE_PATTERN,
                    arguments = listOf(navArgument(AppRoutes.ARG_USERNAME) { type = NavType.StringType })
                ) { entry ->
                    val username = Uri.decode(entry.arguments?.getString(AppRoutes.ARG_USERNAME).orEmpty())
                    val profile by viewModel.observePublicProfile(username).collectAsStateWithLifecycle(initialValue = null)
                    val cachedPosts by viewModel.observeUserCachedPublications(username)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val sub = subscriptions.firstOrNull { it.username.equals(username, ignoreCase = true) }

                    var isLoading by remember(username) { mutableStateOf(false) }
                    var isSubscribing by remember(username) { mutableStateOf(false) }
                    var profileError by remember(username) { mutableStateOf<AppError?>(null) }

                    LaunchedEffect(username) {
                        isLoading = true
                        viewModel.refreshPublicProfile(username, force = false) { err ->
                            profileError = err
                            isLoading = false
                        }
                    }

                    PublicProfileScreen(
                        username = username,
                        profile = profile,
                        subscription = sub,
                        cachedPublications = cachedPosts,
                        postTranslations = postTranslations,
                        textTranslations = textTranslations,
                        isLoading = isLoading,
                        isSubscribing = isSubscribing,
                        errorMessage = profileError?.let { localizedErrorMessage(it) },
                        isOnline = isOnline,
                        allowNetworkImages = allowNetworkImages,
                        onBack = { navController.popBackStack() },
                        onRefresh = {
                            isLoading = true
                            profileError = null
                            viewModel.refreshPublicProfile(username, force = true) { err ->
                                profileError = err
                                isLoading = false
                            }
                        },
                        onFollow = {
                            isSubscribing = true
                            profileError = null
                            viewModel.followUsername(username) { res ->
                                isSubscribing = false
                                if (res is AppResult.Failure) {
                                    profileError = res.error
                                }
                            }
                        },
                        onUnfollow = { subId, retain -> viewModel.unfollow(subId, retain) },
                        onToggleNotifications = { subId, enabled ->
                            viewModel.toggleSubscriptionNotifications(subId, enabled)
                        },
                        onOpenUrl = { url -> BrowserHelper.openUrl(context, url) },
                        onShareProfile = { url -> ShareHelper.shareUrl(context, url) },
                        onOpenPublicationDetail = { pubId ->
                            navController.navigate(AppRoutes.publicationDetail(pubId))
                        },
                        onSharePublication = { pub ->
                            ShareHelper.shareUrl(context, pub.canonicalUrl, pub.title)
                        },
                        onTogglePostTranslation = { pub -> viewModel.togglePublicationTranslation(pub) },
                        onToggleBioTranslation = { key, bioText -> viewModel.toggleTextTranslation(key, bioText) }
                    )
                }

                composable(
                    route = AppRoutes.PUBLICATION_DETAIL_PATTERN,
                    arguments = listOf(navArgument(AppRoutes.ARG_PUBLICATION_ID) { type = NavType.StringType })
                ) { entry ->
                    val pubId = Uri.decode(entry.arguments?.getString(AppRoutes.ARG_PUBLICATION_ID).orEmpty())
                    val publication by viewModel.observePublicationDetail(pubId)
                        .collectAsStateWithLifecycle(initialValue = null)

                    PublicationDetailScreen(
                        publication = publication,
                        allowNetworkImages = allowNetworkImages,
                        translationState = publication?.publicationId?.let { postTranslations[it] },
                        onToggleTranslation = { pub -> viewModel.togglePublicationTranslation(pub) },
                        onBack = { navController.popBackStack() },
                        onMarkRead = { read -> viewModel.setPublicationRead(pubId, read) },
                        onOpenAuthor = { uname -> navController.navigate(AppRoutes.publicProfile(uname)) },
                        onOpenOriginalUrl = { url -> BrowserHelper.openUrl(context, url) },
                        onShare = { pub -> ShareHelper.shareUrl(context, pub.canonicalUrl, pub.title) }
                    )
                }

                composable(AppRoutes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notifications = notifications,
                        allowNetworkImages = allowNetworkImages,
                        permissionGranted = diagnosticsSnapshot.notificationPermissionGranted,
                        appNotificationsEnabled = diagnosticsSnapshot.appNotificationsEnabled,
                        postsChannelEnabled = diagnosticsSnapshot.postsChannelEnabled,
                        globalNotificationsEnabled = settings.globalNotificationsEnabled,
                        onBack = { navController.popBackStack() },
                        onOpenPublication = { item ->
                            viewModel.markNotificationRead(item.notificationId)
                            navController.navigate(AppRoutes.publicationDetail(item.publicationId))
                        },
                        onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        onClearHistory = { viewModel.clearNotificationHistory() },
                        onRequestPermission = onRequestNotificationPermission,
                        onOpenSystemSettings = { BrowserHelper.openAppNotificationSettings(context) },
                        onOpenDiagnostics = { navController.navigate(AppRoutes.DIAGNOSTICS) }
                    )
                }

                composable(AppRoutes.SETTINGS) {
                    val syncTriggeredText = stringResource(R.string.feed_sync_complete)
                    SettingsScreen(
                        settings = settings,
                        account = currentAccount,
                        diagnosticsSnapshot = diagnosticsSnapshot,
                        onBack = { navController.popBackStack() },
                        onAppLanguageChange = viewModel::setAppLanguage,
                        onThemeModeChange = viewModel::setThemeMode,
                        onDynamicColorsChange = viewModel::setDynamicColors,
                        onGlassEnabledChange = viewModel::setGlassEnabled,
                        onGlassIntensityChange = viewModel::setGlassIntensity,
                        onReducedAnimationsChange = viewModel::setReducedAnimations,
                        onPerformanceModeChange = viewModel::setPerformanceMode,
                        onTextSizeChange = viewModel::setTextSizePreset,
                        onProfileEffectsChange = viewModel::setProfileEffectsEnabled,
                        onSyncIntervalChange = viewModel::setSyncInterval,
                        onRefreshAll = {
                            viewModel.refreshFeed()
                            viewModel.emitSnackbar(syncTriggeredText)
                        },
                        onCacheRetentionChange = viewModel::setCacheRetention,
                        onAutoLoadImagesChange = viewModel::setAutoLoadImages,
                        onWifiOnlyMediaChange = viewModel::setWifiOnlyMedia,
                        onClearPostsCache = { viewModel.clearCachedPublications() },
                        onClearImageCache = { viewModel.clearImageCache() },
                        onGlobalNotificationsChange = viewModel::setGlobalNotifications,
                        onNotifPreviewsChange = viewModel::setNotificationPreviews,
                        onNotifGroupingChange = viewModel::setNotificationGrouping,
                        onManagePerSubNotifications = {
                            navController.popBackStack()
                            navigateToPrimary(PrimaryDestination.FOLLOWING)
                        },
                        onOpenSystemNotificationSettings = {
                            BrowserHelper.openAppNotificationSettings(context)
                        },
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onRunManualSyncCheck = { viewModel.runManualSyncDiagnostics() },
                        onSendTestNotification = { viewModel.sendTestNotification() },
                        onSignIn = { viewModel.startOAuth(context) },
                        onOpenAppLinkSettings = { BrowserHelper.openAppByDefaultSettings(context) },
                        onPasteCallbackUrl = { showPasteCallbackDialog = true },
                        onRefreshProfile = { viewModel.refreshOwnProfile() },
                        onSignOut = { wipe -> viewModel.signOut(wipe) },
                        onImportGuestSubscriptions = { viewModel.confirmGuestImport() },
                        onOpenDiagnostics = { navController.navigate(AppRoutes.DIAGNOSTICS) },
                        onOpenUrl = { url -> BrowserHelper.openUrl(context, url) },
                        updateEvaluation = updateEvaluation,
                        onCheckForUpdates = { viewModel.checkForUpdates(force = true) },
                        onUpdateNow = { viewModel.startUpdateDownload(context) },
                        onOpenVersionHistory = { BrowserHelper.openUrl(context, NetworkConfig.GITHUB_RELEASES_HTML_URL) },
                        onAutoCheckOptionalUpdatesChange = viewModel::setAutoCheckOptionalUpdates
                    )
                }

                composable(AppRoutes.DIAGNOSTICS) {
                    DiagnosticsScreen(
                        snapshot = diagnosticsSnapshot,
                        onBack = { navController.popBackStack() },
                        onRunApiChecks = { viewModel.runDiagnosticsApiChecks() },
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onRunManualSyncCheck = { viewModel.runManualSyncDiagnostics() },
                        onSendTestNotification = { viewModel.sendTestNotification() }
                    )
                }
            }

            if (showBottomBar && primaryDestination != null) {
                FloatingGlassBottomNav(
                    selectedDestination = primaryDestination,
                    visible = bottomNavScrollState.isVisible,
                    onSelect = navigateToPrimary,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
        }
    }

    if (showManualSubDialog) {
        val successFormat = stringResource(R.string.manual_sub_success, "%1\$s")
        ManualSubscriptionDialog(
            isLoading = isAddingManualSub,
            errorMessage = manualSubError?.let { localizedErrorMessage(it) },
            onDismiss = { viewModel.closeManualSubscribeDialog() },
            onSubmit = { raw ->
                viewModel.submitManualSubscription(raw) { username ->
                    successFormat.replace("%1\$s", username)
                }
            }
        )
    }

    if (showNotifRationale) {
        NotificationPermissionRationaleDialog(
            onAllow = {
                viewModel.dismissNotificationRationale()
                onRequestNotificationPermission()
            },
            onDismiss = { viewModel.dismissNotificationRationale() }
        )
    }

    if (authProgress is AuthProgressState.Authorizing &&
        currentRoute != AppRoutes.ONBOARDING &&
        !showPasteCallbackDialog
    ) {
        val scheme = MaterialTheme.colorScheme
        LiquidGlassDialog(
            onDismissRequest = { viewModel.dismissAuthPrompt() },
            title = { Text(stringResource(R.string.onboarding_auth_in_progress)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_auth_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { BrowserHelper.openAppByDefaultSettings(context) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.auth_open_applink_settings),
                            color = scheme.onSurface
                        )
                    }
                    Button(
                        onClick = { showPasteCallbackDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.auth_paste_callback_cta))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissAuthPrompt() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showPasteCallbackDialog) {
        PasteOAuthCallbackDialog(
            onDismiss = { showPasteCallbackDialog = false },
            onSubmit = { raw -> viewModel.handlePastedOAuthCallback(raw) }
        )
    }

    val importPrompt = authProgress as? AuthProgressState.PromptGuestImport
    if (importPrompt != null) {
        LiquidGlassDialog(
            onDismissRequest = { viewModel.dismissAuthPrompt() },
            title = { Text(stringResource(R.string.profile_import_guest_title)) },
            text = {
                Text(stringResource(R.string.profile_import_guest_body, importPrompt.guestSubscriptionCount))
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmGuestImport() },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.profile_import_guest_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissAuthPrompt() }) {
                    Text(stringResource(R.string.profile_import_guest_skip))
                }
            }
        )
    }

        // Mandatory obsolete/blocked version gate takes highest priority over optional prompts and main tabs.
        if (updateEvaluation.status == UpdateStatus.OBSOLETE_BLOCKED &&
            (updateEvaluation.hasCompatibleResolveApk || !allowContinueWithoutCompatibleApk)
        ) {
            ObsoleteVersionFullScreenGate(
                evaluation = updateEvaluation,
                downloadState = apkDownloadState,
                onUpdateNow = { viewModel.startUpdateDownload(context) },
                onRetryCheck = { viewModel.checkForUpdates(force = true) },
                onOpenSupport = { BrowserHelper.openUrl(context, NetworkConfig.SUPPORT_URL) },
                onExportLocalData = { viewModel.exportLocalData(context) },
                onContinueWithoutCompatibleApk = if (!updateEvaluation.hasCompatibleResolveApk) {
                    { allowContinueWithoutCompatibleApk = true }
                } else {
                    null
                }
            )
        } else if (updateEvaluation.shouldShowOptionalPrompt && apkDownloadState.phase == ApkDownloadPhase.IDLE) {
            OptionalUpdateModal(
                evaluation = updateEvaluation,
                onUpdateNow = { viewModel.startUpdateDownload(context) },
                onLater = { viewModel.dismissOptionalUpdateForLater() },
                onOpenReleases = { BrowserHelper.openUrl(context, NetworkConfig.GITHUB_RELEASES_HTML_URL) }
            )
        }

        if (apkDownloadState.phase != ApkDownloadPhase.IDLE) {
            ApkDownloadModal(
                state = apkDownloadState,
                onCancel = { viewModel.cancelUpdateDownload() },
                onRetry = { viewModel.startUpdateDownload(context) },
                onGrantInstallPermission = { viewModel.requestUnknownAppSourcesPermission(context) },
                onOpenReleasesFallback = { BrowserHelper.openUrl(context, NetworkConfig.GITHUB_RELEASES_HTML_URL) },
                onDismiss = { viewModel.dismissDownloadModal() }
            )
        }
    }
}
