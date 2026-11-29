package kg.fs.veylo.rss.ui.components.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.LiquidGlassDialog
import kg.fs.veylo.rss.ui.theme.liquidGlass
import kg.fs.veylo.rss.ui.theme.seusPopInEntrance

@Composable
fun OfflineStatusBanner(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(visible = !isOnline, modifier = modifier) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.offline_banner),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurface
                )
            }
        }
    }
}

@Composable
fun EmptyOrErrorState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .seusPopInEntrance(),
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .liquidGlass(shape = RoundedCornerShape(18.dp), elevated = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            if (body.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSecondaryAction,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Text(secondaryActionLabel, color = scheme.onSurface)
                }
            }
        }
    }
}

@Composable
fun InlineErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .liquidGlass(
                shape = RoundedCornerShape(16.dp),
                tintOverride = scheme.errorContainer
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = scheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(
                        text = stringResource(R.string.action_retry),
                        color = scheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun ManualSubscriptionDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme

    LiquidGlassDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.RssFeed,
                contentDescription = null,
                tint = scheme.onSurface
            )
        },
        title = {
            Text(stringResource(R.string.manual_sub_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.manual_sub_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    enabled = !isLoading,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.manual_sub_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.manual_sub_validating),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(input) },
                enabled = !isLoading && input.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.manual_sub_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun NotificationPermissionRationaleDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    LiquidGlassDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = scheme.onSurface
            )
        },
        title = { Text(stringResource(R.string.notifications_permission_title)) },
        text = {
            Text(
                text = stringResource(R.string.notifications_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(onClick = onAllow, shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.notifications_permission_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.notifications_permission_later))
            }
        }
    )
}

@Composable
fun PasteOAuthCallbackDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean
) {
    var input by remember { mutableStateOf("") }
    var invalidFormat by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    LiquidGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_paste_callback_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.auth_paste_callback_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        invalidFormat = false
                    },
                    singleLine = false,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text(stringResource(R.string.auth_paste_callback_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (invalidFormat) {
                    Text(
                        text = stringResource(R.string.error_oauth_state),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val accepted = onSubmit(input)
                    if (accepted) {
                        onDismiss()
                    } else {
                        invalidFormat = true
                    }
                },
                enabled = input.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun localizedErrorMessage(error: AppError): String {
    return when (error) {
        AppError.NoInternet, AppError.DnsFailure -> stringResource(R.string.error_no_internet)
        AppError.InvalidUsername -> stringResource(R.string.error_invalid_username)
        AppError.NotFound -> stringResource(R.string.error_user_not_found)
        AppError.Forbidden -> stringResource(R.string.error_forbidden)
        is AppError.RateLimited -> stringResource(R.string.error_rate_limited)
        is AppError.ServerError -> stringResource(R.string.error_server)
        AppError.Timeout -> stringResource(R.string.error_timeout)
        AppError.InvalidRss, AppError.MalformedXml -> stringResource(R.string.error_invalid_rss)
        AppError.QueryTooLong -> stringResource(R.string.explore_query_too_long)
        AppError.OAuthDenied -> stringResource(R.string.error_oauth_denied)
        AppError.OAuthInvalidState, AppError.OAuthExpiredTransaction, AppError.OAuthCallbackMismatch ->
            stringResource(R.string.error_oauth_state)
        AppError.OAuthInvalidIdToken, AppError.OAuthTokenExchangeFailed ->
            stringResource(R.string.error_oauth_token)
        is AppError.Unknown -> {
            val detail = error.safeDetail
            if (detail != null && detail.startsWith("ALREADY_SUBSCRIBED:")) {
                stringResource(R.string.manual_sub_already_subscribed, detail.substringAfter(":"))
            } else {
                stringResource(R.string.error_generic)
            }
        }
        else -> stringResource(R.string.error_generic)
    }
}
