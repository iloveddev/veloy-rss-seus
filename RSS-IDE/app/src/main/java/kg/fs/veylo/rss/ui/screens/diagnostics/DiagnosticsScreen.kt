package kg.fs.veylo.rss.ui.screens.diagnostics

import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.os.Build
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar

data class DiagnosticsSnapshot(
    val subscriptionCount: Int,
    val cachedPublicationCount: Int,
    val lastSyncTimestamp: Long?,
    val workManagerStatus: String,
    val notificationPermissionGranted: Boolean,
    val lastSafeError: String?,
    val searchApiStatus: String,
    val profileApiStatus: String,
    val isCheckingApis: Boolean
)

@Composable
fun DiagnosticsScreen(
    snapshot: DiagnosticsSnapshot,
    onBack: () -> Unit,
    onRunApiChecks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val appLinkStatus = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val manager = context.getSystemService(DomainVerificationManager::class.java)
                val userState = manager?.getDomainVerificationUserState(context.packageName)
                val hostState = userState?.hostToStateMap?.get(NetworkConfig.OAUTH_REDIRECT_HOST)
                when (hostState) {
                    DomainVerificationUserState.DOMAIN_STATE_VERIFIED -> "Verified"
                    DomainVerificationUserState.DOMAIN_STATE_SELECTED -> "User selected"
                    else -> "Unverified (deploy assetlinks.json)"
                }
            }.getOrDefault("Unavailable")
        } else {
            "API < 31 (legacy intent verification)"
        }
    }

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
                    text = stringResource(R.string.diagnostics_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        )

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
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(14.dp)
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
                            value = "Room SQLite (Active)"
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
                            label = stringResource(R.string.diagnostics_work_status),
                            value = snapshot.workManagerStatus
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
                            label = stringResource(R.string.diagnostics_applink_status),
                            value = appLinkStatus
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_last_error),
                            value = snapshot.lastSafeError ?: stringResource(R.string.diagnostics_none)
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_search_api),
                            value = snapshot.searchApiStatus
                        )
                        DiagnosticRow(
                            label = stringResource(R.string.diagnostics_card_api),
                            value = snapshot.profileApiStatus
                        )
                    }
                }
            }

            item {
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
