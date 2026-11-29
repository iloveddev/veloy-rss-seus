package kg.fs.veylo.rss.ui.screens.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.ui.PostTranslationUiState
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.common.InlineErrorBanner
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.common.SkeletonFeedPlaceholder
import kg.fs.veylo.rss.ui.components.common.VeyloLogo
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.components.publication.ThreadsPublicationItem
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LiquidGlassBackdrop
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    publications: List<FeedPublication>,
    currentAccount: AccountProfile?,
    unreadNotificationsCount: Int,
    isRefreshing: Boolean,
    isInitialLoading: Boolean,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    syncErrorMessage: String?,
    postTranslations: Map<String, PostTranslationUiState>,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfileTab: () -> Unit,
    onOpenExploreTab: () -> Unit,
    onOpenManualSubscribe: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onOpenPublicationDetail: (String) -> Unit,
    onOpenOriginalUrl: (String) -> Unit,
    onSharePublication: (FeedPublication) -> Unit,
    onToggleTranslation: (FeedPublication) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    LiquidGlassBackdrop(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (glass.enabled) Color.Transparent else scheme.background)
        ) {
            GlassTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VeyloLogo(size = 26.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.feed_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenNotifications) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationsCount > 0) {
                                    Badge(
                                        containerColor = scheme.onSurface,
                                        contentColor = scheme.background
                                    ) {
                                        Text(
                                            text = unreadNotificationsCount.coerceAtMost(99).toString()
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = stringResource(R.string.action_notifications)
                            )
                        }
                    }
                    IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clickable { onOpenProfileTab() }
                    ) {
                        UserAvatarWithEffect(
                            avatarUrl = currentAccount?.avatarUrl,
                            displayName = currentAccount?.displayName ?: "G",
                            size = 30.dp,
                            allowNetworkImages = allowNetworkImages
                        )
                    }
                }
            )

            SeusTopProgressBar(visible = isRefreshing || isInitialLoading)

            OfflineStatusBanner(isOnline = isOnline)

            if (currentAccount == null || currentAccount.isGuest) {
                GlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clickable { onOpenProfileTab() }
                ) {
                    Text(
                        text = stringResource(R.string.feed_guest_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            if (!syncErrorMessage.isNullOrBlank()) {
                InlineErrorBanner(message = syncErrorMessage, onRetry = onRefresh)
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    isInitialLoading && publications.isEmpty() -> {
                        SkeletonFeedPlaceholder()
                    }
                    publications.isEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            item {
                                EmptyOrErrorState(
                                    icon = Icons.Rounded.RssFeed,
                                    title = stringResource(R.string.feed_empty_title),
                                    body = stringResource(R.string.feed_empty_body),
                                    primaryActionLabel = stringResource(R.string.feed_explore_users),
                                    onPrimaryAction = onOpenExploreTab,
                                    secondaryActionLabel = stringResource(R.string.action_add_manual),
                                    onSecondaryAction = onOpenManualSubscribe
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp)
                        ) {
                            items(
                                items = publications,
                                key = { it.publicationId }
                            ) { pub ->
                                ThreadsPublicationItem(
                                    publication = pub,
                                    allowNetworkImages = allowNetworkImages,
                                    translationState = postTranslations[pub.publicationId],
                                    onToggleTranslation = { onToggleTranslation(pub) },
                                    onOpenAuthor = onOpenAuthorProfile,
                                    onOpenDetail = onOpenPublicationDetail,
                                    onOpenOriginal = onOpenOriginalUrl,
                                    onShare = onSharePublication
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
