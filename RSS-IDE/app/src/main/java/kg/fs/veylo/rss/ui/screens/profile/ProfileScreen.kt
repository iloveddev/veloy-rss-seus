package kg.fs.veylo.rss.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.PublicProfile
import kg.fs.veylo.rss.domain.SubscriptionItem
import kg.fs.veylo.rss.ui.components.common.InlineErrorBanner
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.ReputationAndBadgesRow
import kg.fs.veylo.rss.ui.components.profile.StatsGlassCard
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.components.publication.ThreadsPublicationItem
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar

@OptIn(ExperimentalLayoutApi::class)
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
    var showSignOutDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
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
        if (isRefreshing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            if (account == null || account.isGuest) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            elevated = true,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.profile_guest_title),
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = stringResource(R.string.profile_guest_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onSignIn,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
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
                val officialUrl = account.profileUrl ?: if (username.isNotBlank()) "${NetworkConfig.SEUS_ORIGIN}/$username" else null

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
                        allowNetworkImages = allowNetworkImages,
                        onOpenUrl = onOpenUrl
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (officialUrl != null) {
                                FilledTonalButton(onClick = { onOpenUrl(officialUrl) }) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_open_original))
                                }
                                OutlinedButton(onClick = { onShareProfile(officialUrl) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_share))
                                }
                            }
                            OutlinedButton(
                                onClick = { showSignOutDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.profile_sign_out))
                            }
                        }

                        enrichedCard?.stats?.let { stats ->
                            OfficialStatsCard(stats = stats)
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
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_body)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(false)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.profile_sign_out_keep))
                    }
                    OutlinedButton(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(true)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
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

@OptIn(ExperimentalLayoutApi::class)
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
    val profileUrl = "${NetworkConfig.SEUS_ORIGIN}/${username.lowercase()}"
    var showUnfollowDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            },
            title = {
                Text(
                    text = profile?.displayName ?: "@$username",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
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
        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (!errorMessage.isNullOrBlank()) {
            InlineErrorBanner(message = errorMessage, onRetry = onRefresh)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            item {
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
                    allowNetworkImages = allowNetworkImages,
                    onOpenUrl = onOpenUrl
                )
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isFollowing = subscription != null && !subscription.archived
                        if (isFollowing && subscription != null) {
                            FilledTonalButton(onClick = { showUnfollowDialog = true }) {
                                Text(stringResource(R.string.action_following))
                            }
                            OutlinedButton(
                                onClick = {
                                    onToggleNotifications(subscription.subscriptionId, !subscription.notificationsEnabled)
                                }
                            ) {
                                Icon(
                                    imageVector = if (subscription.notificationsEnabled) {
                                        Icons.Rounded.NotificationsActive
                                    } else {
                                        Icons.Rounded.NotificationsOff
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (subscription.notificationsEnabled) {
                                        stringResource(R.string.following_notifications_on)
                                    } else {
                                        stringResource(R.string.following_notifications_off)
                                    }
                                )
                            }
                        } else {
                            Button(onClick = onFollow, enabled = !isSubscribing) {
                                if (isSubscribing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(stringResource(R.string.action_follow))
                            }
                        }

                        OutlinedButton(onClick = { onOpenUrl(profileUrl) }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_original))
                        }
                    }

                    profile?.stats?.let { stats ->
                        OfficialStatsCard(stats = stats)
                    }

                    if (!profile?.managedBoards.isNullOrEmpty() || !profile?.managedTopics.isNullOrEmpty()) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!profile?.managedBoards.isNullOrEmpty()) {
                                    Text(
                                        text = "${stringResource(R.string.profile_managed_boards)}: ${profile!!.managedBoards.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (!profile?.managedTopics.isNullOrEmpty()) {
                                    Text(
                                        text = "${stringResource(R.string.profile_managed_topics)}: ${profile!!.managedTopics.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_cached_posts_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (cachedPublications.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.profile_no_cached_posts, username),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        }
    }

    if (showUnfollowDialog && subscription != null) {
        AlertDialog(
            onDismissRequest = { showUnfollowDialog = false },
            title = { Text(stringResource(R.string.following_unfollow_title, username)) },
            text = { Text(stringResource(R.string.following_unfollow_body, username)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            showUnfollowDialog = false
                            onUnfollow(subscription.subscriptionId, true)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.following_unfollow_archive))
                    }
                    OutlinedButton(
                        onClick = {
                            showUnfollowDialog = false
                            onUnfollow(subscription.subscriptionId, false)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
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
    namePerk: kg.fs.veylo.rss.domain.NamePerk?,
    avatarEffect: kg.fs.veylo.rss.domain.AvatarEffect?,
    badges: List<kg.fs.veylo.rss.domain.ProfileBadge>,
    allowNetworkImages: Boolean,
    onOpenUrl: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                scheme.primaryContainer,
                                scheme.secondaryContainer,
                                scheme.tertiaryContainer
                            )
                        )
                    )
            )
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
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .offset(y = (-36).dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.background)
                    .border(3.dp, scheme.background, CircleShape)
                    .padding(2.dp)
            ) {
                UserAvatarWithEffect(
                    avatarUrl = avatarUrl,
                    displayName = displayName,
                    size = 82.dp,
                    avatarEffect = avatarEffect,
                    allowNetworkImages = allowNetworkImages
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-24).dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PersonalizedDisplayName(
                displayName = displayName,
                namePerk = namePerk,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 2
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (username.isNotBlank()) {
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
                if (!accountType.isNullOrBlank() && accountType != "standard") {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = scheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = accountType,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (!bio.isNullOrBlank()) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface
                )
            }

            ReputationAndBadgesRow(
                growthLevel = growthLevel,
                growthName = growthName,
                growthBadgePngUrl = growthBadgePngUrl,
                staff = staff,
                badges = badges,
                allowNetworkImages = allowNetworkImages
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!website.isNullOrBlank()) {
                    AssistChip(
                        onClick = { onOpenUrl(website) },
                        leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.profile_website)) }
                    )
                }
                if (!github.isNullOrBlank()) {
                    val ghUrl = if (github.startsWith("https://", ignoreCase = true)) {
                        github
                    } else {
                        "https://github.com/${github.trimStart('@')}"
                    }
                    AssistChip(
                        onClick = { onOpenUrl(ghUrl) },
                        leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.profile_github)) }
                    )
                }
                val parsedJoined = DateTimeUtils.parseRssOrIsoDate(createdAt).epochMillis
                if (parsedJoined != null) {
                    Text(
                        text = stringResource(
                            R.string.profile_joined,
                            DateTimeUtils.formatDateOnlyLocal(parsedJoined)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun OfficialStatsCard(stats: kg.fs.veylo.rss.domain.PublicStats) {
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
