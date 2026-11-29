package kg.fs.veylo.rss.update.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.update.domain.ApkDownloadPhase
import kg.fs.veylo.rss.update.domain.ApkDownloadState
import kg.fs.veylo.rss.update.domain.ApkVerificationFailure
import kg.fs.veylo.rss.update.domain.UpdateEvaluation
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Custom Shadcn/Threads optional update modal when a newer non-obsolete release is published.
 */
@Composable
fun OptionalUpdateModal(
    evaluation: UpdateEvaluation,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onOpenReleases: () -> Unit
) {
    val release = evaluation.latestRelease ?: return
    val colors = rememberVeyloUpdateColors()
    val hasApk = evaluation.hasCompatibleResolveApk

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        VeyloUpdateSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 430.dp),
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VeyloUpdateBadge(
                        text = stringResource(R.string.update_status_available),
                        tone = VeyloBadgeTone.INFO,
                        icon = VeyloUpdateIcons.Download
                    )
                    Text(
                        text = "v${evaluation.installedVersion.versionName} → v${release.versionName}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.mutedForeground
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.update_modal_title, release.versionName),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.foreground
                    )
                    val metaSize = evaluation.selectedApkAsset?.sizeBytes?.takeIf { it > 0L }
                    if (metaSize != null) {
                        Text(
                            text = "${evaluation.selectedApkAsset.name} · ${formatBytesHuman(metaSize)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground
                        )
                    }
                }

                if (release.body.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surfaceMuted)
                            .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(9.dp))
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.update_whats_new),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.foreground
                        )
                        Text(
                            text = release.body.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground
                        )
                    }
                }

                if (hasApk) {
                    VeyloUpdateButton(
                        text = stringResource(R.string.update_action_now),
                        onClick = onUpdateNow,
                        variant = VeyloButtonVariant.PRIMARY,
                        leadingIcon = VeyloUpdateIcons.Download,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    VeyloUpdateButton(
                        text = stringResource(R.string.update_action_history),
                        onClick = onOpenReleases,
                        variant = VeyloButtonVariant.PRIMARY,
                        leadingIcon = VeyloUpdateIcons.ArrowUpRight,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                VeyloUpdateButton(
                    text = stringResource(R.string.update_action_later),
                    onClick = onLater,
                    variant = VeyloButtonVariant.OUTLINE,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Full-screen mandatory gate shown when the installed version is explicitly blocked
 * or below minimum_version_code in unversioned.json.
 * Never displays "Later" when a compatible APK exists, preserves local data,
 * provides local data export, and never traps the user if no compatible APK exists.
 */
@Composable
fun ObsoleteVersionFullScreenGate(
    evaluation: UpdateEvaluation,
    downloadState: ApkDownloadState,
    onUpdateNow: () -> Unit,
    onRetryCheck: () -> Unit,
    onOpenSupport: () -> Unit,
    onExportLocalData: () -> Unit,
    onContinueWithoutCompatibleApk: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = rememberVeyloUpdateColors()
    val scroll = rememberScrollState()
    val blockInteractionSource = remember { MutableInteractionSource() }

    BackHandler(enabled = evaluation.hasCompatibleResolveApk) {
        // Hard block back navigation whenever a resolving compatible APK is available.
    }

    val reasonDisplay = evaluation.blockReason?.takeIf { it.isNotBlank() } ?: run {
        if (evaluation.matchedByMinimumCode) {
            stringResource(R.string.update_obsolete_reason_minimum)
        } else {
            stringResource(R.string.update_obsolete_reason_default)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                interactionSource = blockInteractionSource,
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.dangerBg)
                        .border(BorderStroke(1.dp, colors.danger.copy(alpha = 0.35f)), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VeyloUpdateIcons.ShieldAlert,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(20.dp)
                    )
                }
                VeyloUpdateBadge(
                    text = stringResource(R.string.update_status_obsolete),
                    tone = VeyloBadgeTone.DANGER
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.update_obsolete_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.foreground
                )
                Text(
                    text = stringResource(R.string.update_obsolete_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground
                )
            }

            // Reason callout
            VeyloUpdateSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 11.dp,
                elevated = true,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.update_reason_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.danger
                    )
                    Text(
                        text = reasonDisplay,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.foreground
                    )
                }
            }

            // Version metadata table
            VeyloUpdateSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 11.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetadataPairRow(
                        label = stringResource(R.string.update_installed_version),
                        value = "v${evaluation.installedVersion.versionName} (${evaluation.installedVersion.versionCode})",
                        colors = colors
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    MetadataPairRow(
                        label = stringResource(R.string.update_latest_version),
                        value = evaluation.latestRelease?.let { "v${it.versionName}" }
                            ?: stringResource(R.string.update_unavailable_value),
                        colors = colors
                    )
                    if (!evaluation.latestRelease?.body.isNullOrBlank()) {
                        HorizontalDivider(thickness = 1.dp, color = colors.border)
                        Text(
                            text = stringResource(R.string.update_whats_new),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.foreground
                        )
                        Text(
                            text = evaluation.latestRelease!!.body.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (evaluation.hasCompatibleResolveApk) {
                val isDownloading = downloadState.phase == ApkDownloadPhase.DOWNLOADING ||
                    downloadState.phase == ApkDownloadPhase.VERIFYING_CHECKSUM ||
                    downloadState.phase == ApkDownloadPhase.VERIFYING_PACKAGE
                VeyloUpdateButton(
                    text = stringResource(R.string.update_action_now),
                    onClick = onUpdateNow,
                    variant = VeyloButtonVariant.PRIMARY,
                    leadingIcon = VeyloUpdateIcons.Download,
                    isLoading = isDownloading,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Inform user clearly and avoid dead-end trapping when no resolving APK exists
                VeyloUpdateSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 11.dp,
                    elevated = true,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.update_no_compatible_apk_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.warning
                        )
                        Text(
                            text = stringResource(R.string.update_no_compatible_apk_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VeyloUpdateButton(
                    text = stringResource(R.string.action_retry),
                    onClick = onRetryCheck,
                    variant = VeyloButtonVariant.OUTLINE,
                    leadingIcon = VeyloUpdateIcons.RefreshCw,
                    isLoading = evaluation.isChecking,
                    modifier = Modifier.weight(1f)
                )
                VeyloUpdateButton(
                    text = stringResource(R.string.update_action_support),
                    onClick = onOpenSupport,
                    variant = VeyloButtonVariant.OUTLINE,
                    leadingIcon = VeyloUpdateIcons.ArrowUpRight,
                    modifier = Modifier.weight(1f)
                )
            }

            VeyloUpdateButton(
                text = stringResource(R.string.update_action_export_data),
                onClick = onExportLocalData,
                variant = VeyloButtonVariant.OUTLINE,
                leadingIcon = VeyloUpdateIcons.FileDown,
                modifier = Modifier.fillMaxWidth()
            )

            if (!evaluation.hasCompatibleResolveApk && onContinueWithoutCompatibleApk != null) {
                VeyloUpdateButton(
                    text = stringResource(R.string.update_action_later),
                    onClick = onContinueWithoutCompatibleApk,
                    variant = VeyloButtonVariant.GHOST,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = stringResource(R.string.update_data_preserved_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedForeground
            )
        }
    }
}

/**
 * Custom Shadcn/Threads modal displaying real-time APK download progress, integrity/signature
 * verification steps, permission authorization prompt, cancel, and retry controls.
 */
@Composable
fun ApkDownloadModal(
    state: ApkDownloadState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenReleasesFallback: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state.phase == ApkDownloadPhase.IDLE) return
    val colors = rememberVeyloUpdateColors()
    val dismissible = state.phase == ApkDownloadPhase.CANCELLED ||
        state.phase == ApkDownloadPhase.FAILED ||
        state.phase == ApkDownloadPhase.INSTALLER_LAUNCHED ||
        state.phase == ApkDownloadPhase.PERMISSION_REQUIRED

    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        VeyloUpdateSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp),
            cornerRadius = 14.dp,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val versionSuffix = state.targetVersionName?.let { "v$it" }.orEmpty()
                    Text(
                        text = stringResource(R.string.update_download_title, versionSuffix).trim(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.foreground
                    )
                    if (!state.assetName.isNullOrBlank()) {
                        Text(
                            text = state.assetName,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp)
                        )
                    }
                }

                when (state.phase) {
                    ApkDownloadPhase.DOWNLOADING,
                    ApkDownloadPhase.VERIFYING_CHECKSUM,
                    ApkDownloadPhase.VERIFYING_PACKAGE -> {
                        val isDownloading = state.phase == ApkDownloadPhase.DOWNLOADING
                        val indeterminate = isDownloading && state.totalBytes <= 0L
                        val barProgress = if (isDownloading) state.progressFraction else 1f
                        VeyloUpdateProgressBar(
                            progress = barProgress,
                            indeterminate = indeterminate
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val statusLabel = when (state.phase) {
                                ApkDownloadPhase.DOWNLOADING -> stringResource(R.string.update_phase_downloading)
                                ApkDownloadPhase.VERIFYING_CHECKSUM -> stringResource(R.string.update_phase_verifying_sha)
                                ApkDownloadPhase.VERIFYING_PACKAGE -> stringResource(R.string.update_phase_verifying_pkg)
                                else -> ""
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )

                            val pct = if (state.totalBytes > 0L) {
                                "${(state.progressFraction * 100f).roundToInt().coerceIn(0, 100)}%"
                            } else {
                                ""
                            }
                            val sizeLabel = if (state.totalBytes > 0L) {
                                "${formatBytesHuman(state.bytesDownloaded)} / ${formatBytesHuman(state.totalBytes)}"
                            } else if (state.bytesDownloaded > 0L) {
                                formatBytesHuman(state.bytesDownloaded)
                            } else {
                                ""
                            }
                            Text(
                                text = listOf(pct, sizeLabel).filter { it.isNotEmpty() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.foreground
                            )
                        }

                        VeyloUpdateButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onCancel,
                            variant = VeyloButtonVariant.OUTLINE,
                            leadingIcon = VeyloUpdateIcons.Close,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ApkDownloadPhase.PERMISSION_REQUIRED -> {
                        Text(
                            text = stringResource(R.string.update_permission_install_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground
                        )
                        VeyloUpdateButton(
                            text = stringResource(R.string.update_permission_install_cta),
                            onClick = onGrantInstallPermission,
                            variant = VeyloButtonVariant.PRIMARY,
                            leadingIcon = VeyloUpdateIcons.ArrowUpRight,
                            modifier = Modifier.fillMaxWidth()
                        )
                        VeyloUpdateButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onDismiss,
                            variant = VeyloButtonVariant.OUTLINE,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ApkDownloadPhase.READY_TO_INSTALL,
                    ApkDownloadPhase.INSTALLER_LAUNCHED -> {
                        VeyloUpdateBadge(
                            text = if (state.sha256Verified) {
                                stringResource(R.string.update_verified_sha_badge)
                            } else {
                                stringResource(R.string.update_verified_pkg_badge)
                            },
                            tone = VeyloBadgeTone.SUCCESS,
                            icon = VeyloUpdateIcons.CheckCircle
                        )
                        Text(
                            text = stringResource(R.string.update_installer_launched_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground
                        )
                        VeyloUpdateButton(
                            text = stringResource(R.string.action_close),
                            onClick = onDismiss,
                            variant = VeyloButtonVariant.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ApkDownloadPhase.CANCELLED -> {
                        Text(
                            text = stringResource(R.string.update_download_cancelled),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VeyloUpdateButton(
                                text = stringResource(R.string.action_close),
                                onClick = onDismiss,
                                variant = VeyloButtonVariant.OUTLINE,
                                modifier = Modifier.weight(1f)
                            )
                            VeyloUpdateButton(
                                text = stringResource(R.string.action_retry),
                                onClick = onRetry,
                                variant = VeyloButtonVariant.PRIMARY,
                                leadingIcon = VeyloUpdateIcons.RefreshCw,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    ApkDownloadPhase.FAILED -> {
                        val failureMsg = when (state.failure) {
                            ApkVerificationFailure.SHA256_MISMATCH -> stringResource(R.string.update_error_sha256)
                            ApkVerificationFailure.PACKAGE_NAME_MISMATCH -> stringResource(R.string.update_error_package)
                            ApkVerificationFailure.VERSION_NOT_HIGHER -> stringResource(R.string.update_error_version_downgrade)
                            ApkVerificationFailure.SIGNATURE_MISMATCH -> stringResource(R.string.update_error_signature)
                            ApkVerificationFailure.DOWNLOADED_VERSION_BLOCKED -> stringResource(R.string.update_error_blocked_apk)
                            ApkVerificationFailure.NO_COMPATIBLE_APK -> stringResource(R.string.update_error_no_apk)
                            ApkVerificationFailure.CORRUPT_APK -> stringResource(R.string.update_error_corrupt)
                            ApkVerificationFailure.INSTALLER_LAUNCH_FAILED -> stringResource(R.string.update_error_installer)
                            ApkVerificationFailure.NETWORK_ERROR, null -> stringResource(R.string.update_error_network)
                        }
                        VeyloUpdateBadge(
                            text = stringResource(R.string.update_error_badge),
                            tone = VeyloBadgeTone.DANGER,
                            icon = VeyloUpdateIcons.ShieldAlert
                        )
                        Text(
                            text = failureMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.foreground
                        )
                        if (!state.errorDetail.isNullOrBlank()) {
                            Text(
                                text = state.errorDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VeyloUpdateButton(
                                text = stringResource(R.string.action_close),
                                onClick = onDismiss,
                                variant = VeyloButtonVariant.OUTLINE,
                                modifier = Modifier.weight(1f)
                            )
                            VeyloUpdateButton(
                                text = stringResource(R.string.action_retry),
                                onClick = onRetry,
                                variant = VeyloButtonVariant.PRIMARY,
                                leadingIcon = VeyloUpdateIcons.RefreshCw,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        VeyloUpdateButton(
                            text = stringResource(R.string.update_action_history),
                            onClick = onOpenReleasesFallback,
                            variant = VeyloButtonVariant.GHOST,
                            leadingIcon = VeyloUpdateIcons.ArrowUpRight,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ApkDownloadPhase.IDLE -> Unit
                }
            }
        }
    }
}

@Composable
private fun MetadataPairRow(
    label: String,
    value: String,
    colors: VeyloUpdateColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedForeground
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.foreground
        )
    }
}

internal fun formatBytesHuman(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
