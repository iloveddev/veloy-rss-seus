package kg.fs.veylo.rss.ui.screens.diagnostics

import android.content.Context
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.BrowserHelper
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.sync.WorkStateCode
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar

enum class ApiDiagStatus {
    NOT_TESTED,
    OK,
    ERROR
}

private enum class AppLinkDiagState {
    VERIFIED,
    SELECTED,
    UNVERIFIED,
    UNAVAILABLE,
    LEGACY
}

data class DiagnosticsSnapshot(
    val subscriptionCount: Int = 0,
    val cachedPublicationCount: Int = 0,
    val lastSyncTimestamp: Long? = null,
    val lastSuccessfulSyncTimestamp: Long? = null,
    val workStateCode: WorkStateCode = WorkStateCode.NOT_SCHEDULED,
    val notificationPermissionGranted: Boolean = false,
    val appNotificationsEnabled: Boolean = false,
    val postsChannelEnabled: Boolean = false,
    val lastNotificationDeliveryStatus: String? = null,
    val lastSafeError: String? = null,
    val searchApiStatus: ApiDiagStatus = ApiDiagStatus.NOT_TESTED,
    val searchApiErrorCode: String? = null,
    val profileApiStatus: ApiDiagStatus = ApiDiagStatus.NOT_TESTED,
    val profileApiErrorCode: String? = null,
    val isCheckingApis: Boolean = false,
    val isSyncingNow: Boolean = false
)

@Composable
fun DiagnosticsScreen(
    snapshot: DiagnosticsSnapshot,
    onBack: () -> Unit,
    onRunApiChecks: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRunManualSyncCheck: () -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    var appLinkState by remember { mutableStateOf(resolveAppLinkState(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appLinkState = resolveAppLinkState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val workLabel = when (snapshot.workStateCode) {
        WorkStateCode.SCHEDULED -> stringResource(R.string.diag_work_scheduled)
        WorkStateCode.RUNNING -> stringResource(R.string.diag_work_running)
        WorkStateCode.SUCCEEDED -> stringResource(R.string.diag_work_succeeded)
        WorkStateCode.WAITING_NETWORK -> stringResource(R.string.diag_work_waiting_network)
        WorkStateCode.MANUAL_ONLY -> stringResource(R.string.diag_work_manual_only)
        WorkStateCode.FAILED -> stringResource(R.string.diag_work_failed)
        WorkStateCode.NOT_SCHEDULED -> stringResource(R.string.diag_work_not_scheduled)
    }

    val appLinkLabel = when (appLinkState) {
        AppLinkDiagState.VERIFIED -> stringResource(R.string.diag_applink_verified)
        AppLinkDiagState.SELECTED -> stringResource(R.string.diag_applink_selected)
        AppLinkDiagState.UNVERIFIED -> stringResource(R.string.diag_applink_unverified)
        AppLinkDiagState.UNAVAILABLE -> stringResource(R.string.diag_applink_unavailable)
        AppLinkDiagState.LEGACY -> stringResource(R.string.diag_applink_legacy)
    }

    val notifDeliveryLabel = formatDeliveryStatusLabel(snapshot.lastNotificationDeliveryStatus)

    val searchStatusLabel = when (snapshot.searchApiStatus) {
        ApiDiagStatus.NOT_TESTED -> stringResource(R.string.diag_not_tested)
        ApiDiagStatus.OK -> stringResource(R.string.diag_reachable_ok)
        ApiDiagStatus.ERROR -> stringResource(R.string.diag_api_error_fmt, snapshot.searchApiErrorCode ?: "ERR")
    }
    val profileStatusLabel = when (snapshot.profileApiStatus) {
        ApiDiagStatus.NOT_TESTED -> stringResource(R.string.diag_not_tested)
        ApiDiagStatus.OK -> stringResource(R.string.diag_reachable_ok)
        ApiDiagStatus.ERROR -> stringResource(R.string.diag_api_error_fmt, snapshot.profileApiErrorCode ?: "ERR")
    }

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
                    text = stringResource(R.string.diagnostics_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        )

        SeusTopProgressBar(visible = snapshot.isCheckingApis || snapshot.isSyncingNow)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.diagnostics_security_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }

            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_app_version),
                            value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_android_version),
                            value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_db_status),
                            value = stringResource(R.string.diag_db_active)
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_sub_count),
                            value = snapshot.subscriptionCount.toString()
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_post_count),
                            value = snapshot.cachedPublicationCount.toString()
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_last_sync),
                            value = snapshot.lastSyncTimestamp?.let { DateTimeUtils.formatFullLocal(it) }
                                ?: stringResource(R.string.following_never_synced)
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_last_success_sync),
                            value = snapshot.lastSuccessfulSyncTimestamp?.let { DateTimeUtils.formatFullLocal(it) }
                                ?: stringResource(R.string.following_never_synced)
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_work_status),
                            value = workLabel
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_notif_perm),
                            value = if (snapshot.notificationPermissionGranted) {
                                stringResource(R.string.diagnostics_granted)
                            } else {
                                stringResource(R.string.diagnostics_denied)
                            }
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_notif_system_enabled),
                            value = if (snapshot.appNotificationsEnabled) {
                                stringResource(R.string.diagnostics_enabled)
                            } else {
                                stringResource(R.string.diagnostics_disabled)
                            }
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_notif_channel_posts),
                            value = if (snapshot.postsChannelEnabled) {
                                stringResource(R.string.diagnostics_enabled)
                            } else {
                                stringResource(R.string.diagnostics_disabled)
                            }
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_notif_last_delivery),
                            value = notifDeliveryLabel
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_applink_status),
                            value = appLinkLabel
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_last_error),
                            value = snapshot.lastSafeError ?: stringResource(R.string.diagnostics_none)
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_search_api),
                            value = searchStatusLabel
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_card_api),
                            value = profileStatusLabel
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!snapshot.notificationPermissionGranted) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text(stringResource(R.string.notifications_enable_permission_action))
                        }
                    }

                    OutlinedButton(
                        onClick = onRunManualSyncCheck,
                        enabled = !snapshot.isSyncingNow,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.diagnostics_run_sync_now),
                            color = scheme.onSurface
                        )
                    }

                    OutlinedButton(
                        onClick = onSendTestNotification,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_send_test_action),
                            color = scheme.onSurface
                        )
                    }

                    OutlinedButton(
                        onClick = { BrowserHelper.openAppNotificationSettings(context) },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_open_system_settings),
                            color = scheme.onSurface
                        )
                    }

                    OutlinedButton(
                        onClick = { BrowserHelper.openAppByDefaultSettings(context) },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auth_open_applink_settings),
                            color = scheme.onSurface
                        )
                    }

                    Button(
                        onClick = onRunApiChecks,
                        enabled = !snapshot.isCheckingApis,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(stringResource(R.string.diagnostics_run_checks))
                    }
                }
            }
        }
    }
}

@Composable
fun formatDeliveryStatusLabel(rawStatus: String?): String {
    return when {
        rawStatus == null -> stringResource(R.string.diagnostics_none)
        rawStatus == "DELIVERED" -> stringResource(R.string.diag_delivery_delivered)
        rawStatus == "MUTED_GLOBAL" -> stringResource(R.string.diag_delivery_muted_global)
        rawStatus == "SKIPPED_INACTIVE_ACCOUNT" -> stringResource(R.string.diag_delivery_inactive_account)
        rawStatus.contains("PERMISSION_DENIED") -> stringResource(R.string.diag_delivery_perm_denied)
        rawStatus.contains("APP_NOTIFICATIONS_DISABLED") -> stringResource(R.string.diag_delivery_app_disabled)
        rawStatus.contains("CHANNEL_MUTED") -> stringResource(R.string.diag_delivery_channel_muted)
        rawStatus.contains("DISPATCH_FAILED") -> stringResource(R.string.diag_delivery_failed)
        else -> rawStatus
    }
}

private fun resolveAppLinkState(context: Context): AppLinkDiagState {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            val manager = context.getSystemService(DomainVerificationManager::class.java)
            val userState = manager?.getDomainVerificationUserState(context.packageName)
            val hostState = userState?.hostToStateMap?.get(NetworkConfig.OAUTH_REDIRECT_HOST)
            when (hostState) {
                DomainVerificationUserState.DOMAIN_STATE_VERIFIED -> AppLinkDiagState.VERIFIED
                DomainVerificationUserState.DOMAIN_STATE_SELECTED -> AppLinkDiagState.SELECTED
                else -> AppLinkDiagState.UNVERIFIED
            }
        }.getOrDefault(AppLinkDiagState.UNAVAILABLE)
    } else {
        AppLinkDiagState.LEGACY
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(0.52f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                modifier = Modifier.weight(0.48f)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
    }
}
