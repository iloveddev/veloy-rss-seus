package kg.fs.veylo.rss.ui.screens.profile

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.AvatarEffect
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.NamePerk
import kg.fs.veylo.rss.domain.ProfileBadge
import kg.fs.veylo.rss.domain.PublicProfile
import kg.fs.veylo.rss.domain.PublicStats
import kg.fs.veylo.rss.domain.SubscriptionItem
import kg.fs.veylo.rss.ui.components.common.InlineErrorBanner
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.profile.GrowthLevelLine
import kg.fs.veylo.rss.ui.components.profile.InlineTabularStatsRow
import kg.fs.veylo.rss.ui.components.profile.MinimalistMicroBadge
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.ReputationAndBadgesRow
import kg.fs.veylo.rss.ui.components.profile.StatsGlassCard
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.components.publication.ThreadsPublicationItem
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusMotion
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar

@Composable
fun OwnProfileScreen(
    account: AccountProfile?,
    enrichedCard: PublicProfile?,
    localSubscriptionsCount: Int,
    cachedPublicationsCount: Int,
    unreadCount: Int,
    isRefreshing: Boolean,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    onRefreshProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShareProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var showSignOutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        GlassTopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                if (account != null && !account.isGuest) {
                    IconButton(onClick = onRefreshProfile, enabled = !isRefreshing) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.action_settings))
                }
            }
        )

        OfflineStatusBanner(isOnline = isOnline)
        SeusTopProgressBar(visible = isRefreshing)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            if (account == null || account.isGuest) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = scheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, scheme.outlineVariant),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonOutline,
                                            contentDescription = null,
                                            tint = scheme.onSurface,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.profile_guest_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.profile_guest_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onSignIn,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.profile_sign_in_cta))
                                }
                            }
                        }

                        StatsGlassCard(
                            title = stringResource(R.string.profile_local_stats),
                            items = listOf(
                                stringResource(R.string.profile_stat_local_subs) to localSubscriptionsCount.toString(),
                                stringResource(R.string.profile_stat_cached_posts) to cachedPublicationsCount.toString(),
                                stringResource(R.string.profile_stat_unread_posts) to unreadCount.toString()
                            )
                        )
                    }
                }
            } else {
                val displayName = enrichedCard?.displayName ?: account.displayName
                val username = enrichedCard?.username ?: account.username.orEmpty()
                val avatarUrl = enrichedCard?.avatarUrl ?: account.avatarUrl
                val coverUrl = enrichedCard?.coverUrl ?: account.coverUrl
                val bio = enrichedCard?.bio ?: account.bio
                val website = enrichedCard?.website ?: account.website
                val github = enrichedCard?.github
                val officialUrl = account.profileUrl
                    ?: if (username.isNotBlank()) "${NetworkConfig.SEUS_ORIGIN}/$username" else null

                item {
                    ProfileHeaderBannerAndIdentity(
                        displayName = displayName,
                        username = username,
                        avatarUrl = avatarUrl,
                        coverUrl = coverUrl,
                        bio = bio,
                        website = website,
                        github = github,
                        createdAt = enrichedCard?.createdAt,
                        staff = enrichedCard?.staff == true,
                        accountType = enrichedCard?.accountType,
                        growthLevel = enrichedCard?.growthLevel,
                        growthName = enrichedCard?.growthName,
                        growthBadgePngUrl = enrichedCard?.growthBadgePngUrl,
                        namePerk = enrichedCard?.namePerk,
                        avatarEffect = enrichedCard?.avatarEffect,
                        badges = enrichedCard?.badges.orEmpty(),
                        managedBoards = enrichedCard?.managedBoards.orEmpty(),
                        managedTopics = enrichedCard?.managedTopics.orEmpty(),
                        stats = enrichedCard?.stats,
                        allowNetworkImages = allowNetworkImages,
                        onOpenUrl = onOpenUrl,
                        actionButtons = {
                            if (officialUrl != null) {
                                Button(
                                    onClick = { onOpenUrl(officialUrl) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.action_open_original),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                BorderedCompactIconButton(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    onClick = { onShareProfile(officialUrl) }
                                )
                            }
                            BorderedCompactIconButton(
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.profile_sign_out),
                                tint = scheme.error,
                                onClick = { showSignOutDialog = true }
                            )
                        }
                    )
                }

                item {
                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatsGlassCard(
                            title = stringResource(R.string.profile_local_stats),
                            items = listOf(
                                stringResource(R.string.profile_stat_local_subs) to localSubscriptionsCount.toString(),
                                stringResource(R.string.profile_stat_cached_posts) to cachedPublicationsCount.toString(),
                                stringResource(R.string.profile_stat_unread_posts) to unreadCount.toString()
                            )
                        )
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            shape = RoundedCornerShape(12.dp),
            containerColor = scheme.surfaceContainer,
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_body)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(false)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.profile_sign_out_keep))
                    }
                    OutlinedButton(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(true)
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.profile_sign_out_wipe))
                    }
                    TextButton(
                        onClick = { showSignOutDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }
}

@Composable
fun PublicProfileScreen(
    username: String,
    profile: PublicProfile?,
    subscription: SubscriptionItem?,
    cachedPublications: List<FeedPublication>,
    isLoading: Boolean,
    isSubscribing: Boolean,
    errorMessage: String?,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: (Long, Boolean) -> Unit,
    onToggleNotifications: (Long, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShareProfile: (String) -> Unit,
    onOpenPublicationDetail: (String) -> Unit,
    onSharePublication: (FeedPublication) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val profileUrl = "${NetworkConfig.SEUS_ORIGIN}/${username.lowercase()}"
    var showUnfollowDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        GlassTopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            title = {
                Text(
                    text = profile?.displayName ?: "@$username",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh))
                }
                IconButton(onClick = { onShareProfile(profileUrl) }) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share))
                }
            }
        )

        OfflineStatusBanner(isOnline = isOnline)
        SeusTopProgressBar(visible = isLoading)
        if (!errorMessage.isNullOrBlank()) {
            InlineErrorBanner(message = errorMessage, onRetry = onRefresh)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            item {
                val isFollowing = subscription != null && !subscription.archived
                ProfileHeaderBannerAndIdentity(
                    displayName = profile?.displayName ?: username,
                    username = profile?.username ?: username,
                    avatarUrl = profile?.avatarUrl,
                    coverUrl = profile?.coverUrl,
                    bio = profile?.bio,
                    website = profile?.website,
                    github = profile?.github,
                    createdAt = profile?.createdAt,
                    staff = profile?.staff == true,
                    accountType = profile?.accountType,
                    growthLevel = profile?.growthLevel,
                    growthName = profile?.growthName,
                    growthBadgePngUrl = profile?.growthBadgePngUrl,
                    namePerk = profile?.namePerk,
                    avatarEffect = profile?.avatarEffect,
                    badges = profile?.badges.orEmpty(),
                    managedBoards = profile?.managedBoards.orEmpty(),
                    managedTopics = profile?.managedTopics.orEmpty(),
                    stats = profile?.stats,
                    allowNetworkImages = allowNetworkImages,
                    onOpenUrl = onOpenUrl,
                    actionButtons = {
                        if (isFollowing && subscription != null) {
                            Surface(
                                onClick = { showUnfollowDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                color = scheme.surfaceContainer,
                                border = BorderStroke(1.dp, scheme.outlineVariant),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_following),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scheme.onSurface
                                    )
                                }
                            }
                            BorderedCompactIconButton(
                                icon = if (subscription.notificationsEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = if (subscription.notificationsEnabled) {
                                    stringResource(R.string.following_notifications_on)
                                } else {
                                    stringResource(R.string.following_notifications_off)
                                },
                                tint = if (subscription.notificationsEnabled) {
                                    scheme.onSurface
                                } else {
                                    scheme.onSurfaceVariant
                                },
                                onClick = {
                                    onToggleNotifications(
                                        subscription.subscriptionId,
                                        !subscription.notificationsEnabled
                                    )
                                }
                            )
                        } else {
                            Button(
                                onClick = onFollow,
                                enabled = !isSubscribing,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                if (isSubscribing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = scheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_follow),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        BorderedCompactIconButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.action_open_original),
                            onClick = { onOpenUrl(profileUrl) }
                        )
                    }
                )
            }

            // Minimalist underline tab bar matching S.EUS web UI with smooth EaseOutExpo pill indicator
            item {
                val glass = LocalGlassConfig.current
                val tabs = listOf(
                    stringResource(R.string.profile_stat_posts),
                    stringResource(R.string.profile_tab_overview)
                )
                Spacer(Modifier.height(6.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    val tabWidth = maxWidth / tabs.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = tabWidth * selectedTab,
                        animationSpec = tween(
                            durationMillis = if (glass.reducedAnimations) 0 else SeusMotion.DURATION_SLOW,
                            easing = SeusMotion.EaseOutExpo
                        ),
                        label = "profileTabOffset"
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            tabs.forEachIndexed { idx, label ->
                                val isSelected = selectedTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTab = idx }
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = indicatorOffset)
                                .width(tabWidth)
                                .height(2.5.dp)
                                .padding(horizontal = 24.dp)
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(scheme.onSurface)
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
            }

            if (selectedTab == 0) {
                if (cachedPublications.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.profile_no_cached_posts, username),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(
                        items = cachedPublications,
                        key = { it.publicationId }
                    ) { pub ->
                        ThreadsPublicationItem(
                            publication = pub,
                            allowNetworkImages = allowNetworkImages,
                            onOpenAuthor = {},
                            onOpenDetail = onOpenPublicationDetail,
                            onOpenOriginal = onOpenUrl,
                            onShare = onSharePublication
                        )
                    }
                }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        profile?.stats?.let { stats ->
                            val maskedLabel = stringResource(R.string.profile_stat_masked)
                            val followersValue = if (stats.followersMasked || stats.followers == null) {
                                maskedLabel
                            } else {
                                stats.followers.toString()
                            }
                            StatsGlassCard(
                                title = stringResource(R.string.profile_official_stats),
                                items = listOf(
                                    stringResource(R.string.profile_stat_posts) to (stats.posts?.toString() ?: "—"),
                                    stringResource(R.string.profile_stat_followers) to followersValue,
                                    stringResource(R.string.profile_stat_following) to (stats.following?.toString() ?: "—"),
                                    stringResource(R.string.profile_stat_likes) to (stats.likesReceived?.toString() ?: "—")
                                )
                            )
                        }
                        StatsGlassCard(
                            title = stringResource(R.string.profile_local_stats),
                            items = listOf(
                                stringResource(R.string.profile_stat_cached_posts) to cachedPublications.size.toString(),
                                stringResource(R.string.profile_stat_unread_posts) to cachedPublications.count { !it.isRead }.toString()
                            )
                        )
                    }
                }
            }
        }
    }

    if (showUnfollowDialog && subscription != null) {
        AlertDialog(
            onDismissRequest = { showUnfollowDialog = false },
            shape = RoundedCornerShape(12.dp),
            containerColor = scheme.surfaceContainer,
            title = { Text(stringResource(R.string.following_unfollow_title, username)) },
            text = { Text(stringResource(R.string.following_unfollow_body, username)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showUnfollowDialog = false
                            onUnfollow(subscription.subscriptionId, true)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.following_unfollow_archive))
                    }
                    OutlinedButton(
                        onClick = {
                            showUnfollowDialog = false
                            onUnfollow(subscription.subscriptionId, false)
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.following_unfollow_delete))
                    }
                    TextButton(
                        onClick = { showUnfollowDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }
}

@Composable
private fun BorderedCompactIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderBannerAndIdentity(
    displayName: String,
    username: String,
    avatarUrl: String?,
    coverUrl: String?,
    bio: String?,
    website: String?,
    github: String?,
    createdAt: String?,
    staff: Boolean,
    accountType: String?,
    growthLevel: Int?,
    growthName: String?,
    growthBadgePngUrl: String?,
    namePerk: NamePerk?,
    avatarEffect: AvatarEffect?,
    badges: List<ProfileBadge>,
    managedBoards: List<String>,
    managedTopics: List<String>,
    stats: PublicStats?,
    allowNetworkImages: Boolean,
    onOpenUrl: (String) -> Unit,
    actionButtons: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val rssUrl = if (username.isNotBlank()) {
        "${NetworkConfig.SEUS_ORIGIN}/${username.lowercase()}/feed.xml"
    } else {
        null
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Full-bleed edge-to-edge editorial banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            scheme.surfaceContainerHigh,
                            scheme.surfaceContainer,
                            scheme.surfaceContainerLow
                        )
                    )
                )
        ) {
            if (!coverUrl.isNullOrBlank() && allowNetworkImages) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))
                        )
                    )
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = scheme.outlineVariant,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Overlapping squircle avatar on left + right-aligned action buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-34).dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.background)
                    .border(3.dp, scheme.background, RoundedCornerShape(10.dp))
                    .padding(2.dp)
            ) {
                UserAvatarWithEffect(
                    avatarUrl = avatarUrl,
                    displayName = displayName,
                    size = 76.dp,
                    avatarEffect = avatarEffect,
                    allowNetworkImages = allowNetworkImages
                )
            }

            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actionButtons()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-18).dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Name + inline Staff / Role badge
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonalizedDisplayName(
                        displayName = displayName,
                        namePerk = namePerk,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (staff) {
                        MinimalistMicroBadge(
                            label = stringResource(R.string.profile_staff_badge),
                            accentColor = Color(0xFFEAB308)
                        )
                    }
                    if (!accountType.isNullOrBlank() && accountType != "standard") {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = scheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, scheme.outlineVariant)
                        ) {
                            Text(
                                text = accountType,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (username.isNotBlank()) {
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            if (!bio.isNullOrBlank()) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface.copy(alpha = 0.88f)
                )
            }

            GrowthLevelLine(
                growthLevel = growthLevel,
                growthName = growthName,
                growthBadgePngUrl = growthBadgePngUrl,
                allowNetworkImages = allowNetworkImages
            )

            ReputationAndBadgesRow(
                growthLevel = growthLevel,
                growthName = growthName,
                growthBadgePngUrl = growthBadgePngUrl,
                staff = false,
                badges = badges,
                allowNetworkImages = allowNetworkImages,
                showGrowthInline = false
            )

            if (managedBoards.isNotEmpty() || managedTopics.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (managedBoards.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profile_managed_boards),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            managedBoards.forEach { board ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = scheme.surfaceContainer,
                                    border = BorderStroke(1.dp, scheme.outlineVariant)
                                ) {
                                    Text(
                                        text = board,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (managedTopics.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profile_managed_topics),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            managedTopics.forEach { topic ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = scheme.surfaceContainer,
                                    border = BorderStroke(1.dp, scheme.outlineVariant)
                                ) {
                                    Text(
                                        text = topic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Metadata strip (GitHub · Website · RSS · Joined)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!github.isNullOrBlank()) {
                    val ghUrl = if (github.startsWith("https://", ignoreCase = true)) {
                        github
                    } else {
                        "https://github.com/${github.trimStart('@')}"
                    }
                    val ghDisplay = github.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    Row(
                        modifier = Modifier.clickable { onOpenUrl(ghUrl) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Code,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = ghDisplay,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!website.isNullOrBlank()) {
                    val siteDisplay = website.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    Row(
                        modifier = Modifier.clickable { onOpenUrl(website) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = siteDisplay,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (rssUrl != null) {
                    Row(
                        modifier = Modifier.clickable { onOpenUrl(rssUrl) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.RssFeed,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.profile_rss),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }

                val parsedJoined = DateTimeUtils.parseRssOrIsoDate(createdAt).epochMillis
                if (parsedJoined != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.profile_joined,
                                DateTimeUtils.formatDateOnlyLocal(parsedJoined)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (stats != null) {
                val maskedLabel = stringResource(R.string.profile_stat_masked)
                val followersValue = if (stats.followersMasked || stats.followers == null) {
                    maskedLabel
                } else {
                    stats.followers.toString()
                }
                InlineTabularStatsRow(
                    items = buildList {
                        add(stringResource(R.string.profile_stat_following) to (stats.following?.toString() ?: "—"))
                        add(stringResource(R.string.profile_stat_followers) to followersValue)
                        add(stringResource(R.string.profile_stat_likes) to (stats.likesReceived?.toString() ?: "—"))
                        if (stats.posts != null) {
                            add(stringResource(R.string.profile_stat_posts) to stats.posts.toString())
                        }
                    }
                )
            }
        }
    }
}
