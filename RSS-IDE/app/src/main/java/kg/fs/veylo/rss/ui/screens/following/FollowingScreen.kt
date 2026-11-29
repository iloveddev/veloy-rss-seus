package kg.fs.veylo.rss.ui.screens.following

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.FeedStatus
import kg.fs.veylo.rss.domain.SubscriptionItem
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.common.OfflineStatusBanner
import kg.fs.veylo.rss.ui.components.profile.MinimalistMicroBadge
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LiquidGlassDialog
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.liquidGlass

@Composable
fun FollowingScreen(
    subscriptions: List<SubscriptionItem>,
    isOnline: Boolean,
    allowNetworkImages: Boolean,
    listState: LazyListState,
    onAddManual: () -> Unit,
    onExploreUsers: () -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    onOpenOriginalProfile: (String) -> Unit,
    onToggleNotifications: (Long, Boolean) -> Unit,
    onRefreshSubscription: (Long) -> Unit,
    onCopyRssUrl: (String) -> Unit,
    onUnfollow: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val activeSubs = subscriptions.filter { !it.archived }
    val archivedSubs = subscriptions.filter { it.archived }
    var rssUrlDialogTarget by remember { mutableStateOf<SubscriptionItem?>(null) }
    var unfollowDialogTarget by remember { mutableStateOf<SubscriptionItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (glass.enabled) Color.Transparent else scheme.background)
    ) {
        GlassTopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.following_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                IconButton(onClick = onAddManual) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_add_manual)
                    )
                }
            }
        )

        OfflineStatusBanner(isOnline = isOnline)

        if (subscriptions.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.Center
            ) {
                item {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.RssFeed,
                        title = stringResource(R.string.following_empty_title),
                        body = stringResource(R.string.following_empty_body),
                        primaryActionLabel = stringResource(R.string.feed_explore_users),
                        onPrimaryAction = onExploreUsers,
                        secondaryActionLabel = stringResource(R.string.action_add_manual),
                        onSecondaryAction = onAddManual
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp)
            ) {
                items(
                    items = activeSubs,
                    key = { "active_${it.subscriptionId}" }
                ) { item ->
                    SubscriptionRow(
                        item = item,
                        allowNetworkImages = allowNetworkImages,
                        onOpenProfile = { onOpenPublicProfile(item.username) },
                        onToggleNotifications = { enabled ->
                            onToggleNotifications(item.subscriptionId, enabled)
                        },
                        onRefresh = { onRefreshSubscription(item.subscriptionId) },
                        onOpenOriginal = { onOpenOriginalProfile(item.profileUrl) },
                        onViewRssUrl = { rssUrlDialogTarget = item },
                        onCopyRssUrl = { onCopyRssUrl(item.rssUrl) },
                        onRequestUnfollow = { unfollowDialogTarget = item }
                    )
                    if (!glass.enabled) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = scheme.outlineVariant
                        )
                    }
                }

                if (archivedSubs.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.following_archived_section),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                    items(
                        items = archivedSubs,
                        key = { "archived_${it.subscriptionId}" }
                    ) { item ->
                        SubscriptionRow(
                            item = item,
                            allowNetworkImages = allowNetworkImages,
                            onOpenProfile = { onOpenPublicProfile(item.username) },
                            onToggleNotifications = {},
                            onRefresh = {},
                            onOpenOriginal = { onOpenOriginalProfile(item.profileUrl) },
                            onViewRssUrl = { rssUrlDialogTarget = item },
                            onCopyRssUrl = { onCopyRssUrl(item.rssUrl) },
                            onRequestUnfollow = { onUnfollow(item.subscriptionId, false) }
                        )
                        if (!glass.enabled) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = scheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
    }

    rssUrlDialogTarget?.let { target ->
        LiquidGlassDialog(
            onDismissRequest = { rssUrlDialogTarget = null },
            title = { Text(stringResource(R.string.following_rss_dialog_title)) },
            text = {
                Text(
                    text = target.rssUrl,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCopyRssUrl(target.rssUrl)
                        rssUrlDialogTarget = null
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_copy_url))
                }
            },
            dismissButton = {
                TextButton(onClick = { rssUrlDialogTarget = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    unfollowDialogTarget?.let { target ->
        LiquidGlassDialog(
            onDismissRequest = { unfollowDialogTarget = null },
            title = { Text(stringResource(R.string.following_unfollow_title, target.username)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.following_unfollow_body, target.username),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onUnfollow(target.subscriptionId, true)
                            unfollowDialogTarget = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.following_unfollow_archive))
                    }
                    OutlinedButton(
                        onClick = {
                            onUnfollow(target.subscriptionId, false)
                            unfollowDialogTarget = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.following_unfollow_delete))
                    }
                    TextButton(
                        onClick = { unfollowDialogTarget = null },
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
private fun SubscriptionRow(
    item: SubscriptionItem,
    allowNetworkImages: Boolean,
    onOpenProfile: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpenOriginal: () -> Unit,
    onViewRssUrl: () -> Unit,
    onCopyRssUrl: () -> Unit,
    onRequestUnfollow: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    val statusLabel = when (item.feedStatus) {
        FeedStatus.HEALTHY -> stringResource(R.string.following_status_healthy)
        FeedStatus.UNAVAILABLE -> stringResource(R.string.following_status_unavailable)
        FeedStatus.ERROR -> stringResource(R.string.following_status_error)
        FeedStatus.ARCHIVED -> stringResource(R.string.following_archived_badge)
    }
    val statusAccent = when (item.feedStatus) {
        FeedStatus.HEALTHY -> Color(0xFF10B981)
        FeedStatus.ARCHIVED -> Color(0xFF9CA3AF)
        FeedStatus.UNAVAILABLE, FeedStatus.ERROR -> Color(0xFFF87171)
    }

    val lastSyncLabel = if (item.lastSuccessfulSync != null) {
        stringResource(
            R.string.following_last_sync,
            DateTimeUtils.formatCompactLocal(item.lastSuccessfulSync)
        )
    } else {
        stringResource(R.string.following_never_synced)
    }

    val glass = LocalGlassConfig.current
    val rowModifier = if (glass.enabled) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .liquidGlass(shape = RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.Top
    ) {
        UserAvatarWithEffect(
            avatarUrl = item.avatarUrl,
            displayName = item.displayName,
            size = 44.dp,
            allowNetworkImages = allowNetworkImages
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                MinimalistMicroBadge(
                    label = statusLabel,
                    accentColor = statusAccent
                )
            }
            Text(
                text = "@${item.username}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${stringResource(R.string.following_posts_count, item.cachedPublicationCount)} · $lastSyncLabel",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
            if (!item.archived) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (item.notificationsEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (item.notificationsEnabled) scheme.onSurface else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (item.notificationsEnabled) {
                            stringResource(R.string.following_notifications_on)
                        } else {
                            stringResource(R.string.following_notifications_off)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = item.notificationsEnabled,
                        onCheckedChange = onToggleNotifications
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (!item.archived) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_refresh)) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRefresh()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_open_original)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenOriginal()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.following_view_rss)) },
                    leadingIcon = { Icon(Icons.Rounded.RssFeed, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onViewRssUrl()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_copy_url)) },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onCopyRssUrl()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.action_unfollow),
                            color = scheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.PersonRemove,
                            contentDescription = null,
                            tint = scheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRequestUnfollow()
                    }
                )
            }
        }
    }
}
