package kg.fs.veylo.rss.ui.screens.notifications

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.NotificationItem
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LiquidGlassDialog
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.liquidGlass

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    allowNetworkImages: Boolean,
    permissionGranted: Boolean,
    appNotificationsEnabled: Boolean,
    postsChannelEnabled: Boolean,
    globalNotificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenPublication: (NotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    var showClearDialog by remember { mutableStateOf(false) }

    val hasBlockingState = !permissionGranted || !appNotificationsEnabled || !postsChannelEnabled || !globalNotificationsEnabled

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (glass.enabled) Color.Transparent else scheme.background)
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
                    text = stringResource(R.string.notifications_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                IconButton(onClick = onOpenDiagnostics) {
                    Icon(
                        Icons.Rounded.Build,
                        contentDescription = stringResource(R.string.settings_diagnostics)
                    )
                }
                if (notifications.isNotEmpty()) {
                    IconButton(onClick = onMarkAllRead) {
                        Icon(
                            Icons.Rounded.DoneAll,
                            contentDescription = stringResource(R.string.notifications_mark_all_read)
                        )
                    }
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.notifications_clear_history)
                        )
                    }
                }
            }
        )

        if (hasBlockingState) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(20.dp),
                        tintOverride = scheme.errorContainer
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                !permissionGranted -> stringResource(R.string.diag_delivery_perm_denied)
                                !appNotificationsEnabled -> stringResource(R.string.diag_delivery_app_disabled)
                                !postsChannelEnabled -> stringResource(R.string.diag_delivery_channel_muted)
                                else -> stringResource(R.string.diag_delivery_muted_global)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!permissionGranted) {
                            Button(
                                onClick = onRequestPermission,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.notifications_enable_permission_action),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else if (!appNotificationsEnabled || !postsChannelEnabled) {
                            Button(
                                onClick = onOpenSystemSettings,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.notifications_open_system_settings),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenDiagnostics,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_diagnostics),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                EmptyOrErrorState(
                    icon = Icons.Rounded.NotificationsNone,
                    title = stringResource(R.string.notifications_empty_title),
                    body = stringResource(R.string.notifications_empty_body)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
            ) {
                items(
                    items = notifications,
                    key = { it.notificationId }
                ) { item ->
                    NotificationHistoryRow(
                        item = item,
                        allowNetworkImages = allowNetworkImages,
                        onClick = { onOpenPublication(item) }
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

    if (showClearDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.notifications_clear_history)) },
            text = { Text(stringResource(R.string.notifications_clear_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun NotificationHistoryRow(
    item: NotificationItem,
    allowNetworkImages: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    val rowModifier = if (glass.enabled) {
        val tintOverride = if (!item.isRead) scheme.tertiaryContainer else null
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .liquidGlass(
                shape = RoundedCornerShape(20.dp),
                tintOverride = tintOverride
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                if (item.isRead) scheme.background else scheme.surfaceContainerLow
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatarWithEffect(
            avatarUrl = item.authorAvatarUrl,
            displayName = item.authorDisplayName,
            size = 40.dp,
            allowNetworkImages = allowNetworkImages
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "@${item.sourceUsername} · ${item.authorDisplayName}",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.publicationTitle,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.notifications_detected_at,
                    DateTimeUtils.formatCompactLocal(item.detectedAtMillis)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
        if (!item.isRead) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(scheme.onSurface)
            )
        }
    }
}
