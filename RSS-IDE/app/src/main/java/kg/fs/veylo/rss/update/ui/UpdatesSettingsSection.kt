package kg.fs.veylo.rss.update.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.update.domain.SupportStatus
import kg.fs.veylo.rss.update.domain.UpdateEvaluation
import kg.fs.veylo.rss.update.domain.UpdateStatus

/**
 * Custom Shadcn UI + Threads "Actualizaciones" section embedded inside SettingsScreen.
 */
@Composable
fun UpdatesSettingsSection(
    evaluation: UpdateEvaluation,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: () -> Unit,
    onOpenVersionHistory: () -> Unit,
    onAutoCheckOptionalChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = rememberVeyloUpdateColors()

    val (statusLabel, statusTone, statusIcon) = when (evaluation.status) {
        UpdateStatus.UP_TO_DATE -> Triple(
            stringResource(R.string.update_status_uptodate),
            VeyloBadgeTone.SUCCESS,
            VeyloUpdateIcons.CheckCircle
        )
        UpdateStatus.UPDATE_AVAILABLE -> Triple(
            stringResource(R.string.update_status_available),
            VeyloBadgeTone.INFO,
            VeyloUpdateIcons.Download
        )
        UpdateStatus.OBSOLETE_BLOCKED -> Triple(
            stringResource(R.string.update_status_obsolete),
            VeyloBadgeTone.DANGER,
            VeyloUpdateIcons.ShieldAlert
        )
        UpdateStatus.DEV_AHEAD -> Triple(
            stringResource(R.string.update_status_dev),
            VeyloBadgeTone.NEUTRAL,
            VeyloUpdateIcons.CheckCircle
        )
        UpdateStatus.OFFLINE -> Triple(
            stringResource(R.string.update_status_offline),
            VeyloBadgeTone.WARNING,
            VeyloUpdateIcons.WifiOff
        )
    }

    val supportLabel = when (evaluation.supportStatus) {
        SupportStatus.SUPPORTED -> stringResource(R.string.update_support_supported)
        SupportStatus.OBSOLETE -> evaluation.blockReason?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.update_status_obsolete)
        SupportStatus.UNKNOWN_OFFLINE -> stringResource(R.string.update_support_offline)
    }

    VeyloUpdateSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_section_updates),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.foreground
                )
                VeyloUpdateBadge(
                    text = statusLabel,
                    tone = statusTone,
                    icon = statusIcon
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            UpdateInfoRow(
                label = stringResource(R.string.update_installed_version),
                value = "v${evaluation.installedVersion.versionName}",
                monospace = true,
                colors = colors
            )
            UpdateInfoRow(
                label = stringResource(R.string.update_installed_code),
                value = evaluation.installedVersion.versionCode.toString(),
                monospace = true,
                colors = colors
            )
            UpdateInfoRow(
                label = stringResource(R.string.update_latest_version),
                value = evaluation.latestRelease?.let { "v${it.versionName}" }
                    ?: stringResource(R.string.update_unavailable_value),
                monospace = true,
                colors = colors
            )
            UpdateInfoRow(
                label = stringResource(R.string.update_support_status_label),
                value = supportLabel,
                monospace = false,
                colors = colors
            )
            UpdateInfoRow(
                label = stringResource(R.string.update_status_label),
                value = statusLabel,
                monospace = false,
                colors = colors
            )
            UpdateInfoRow(
                label = stringResource(R.string.update_last_checked_label),
                value = evaluation.checkedAtMillis?.let { DateTimeUtils.formatCompactLocal(it) }
                    ?: stringResource(R.string.update_never_checked),
                monospace = false,
                colors = colors
            )

            if (evaluation.status == UpdateStatus.UPDATE_AVAILABLE && evaluation.hasCompatibleResolveApk) {
                VeyloUpdateButton(
                    text = stringResource(
                        R.string.update_install_version_cta,
                        evaluation.latestRelease?.versionName.orEmpty()
                    ),
                    onClick = onUpdateNow,
                    variant = VeyloButtonVariant.PRIMARY,
                    leadingIcon = VeyloUpdateIcons.Download,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VeyloUpdateButton(
                    text = stringResource(R.string.update_check_now),
                    onClick = onCheckForUpdates,
                    variant = if (evaluation.status == UpdateStatus.UPDATE_AVAILABLE) {
                        VeyloButtonVariant.OUTLINE
                    } else {
                        VeyloButtonVariant.PRIMARY
                    },
                    leadingIcon = VeyloUpdateIcons.RefreshCw,
                    isLoading = evaluation.isChecking,
                    modifier = Modifier.weight(1f)
                )
                VeyloUpdateButton(
                    text = stringResource(R.string.update_action_history),
                    onClick = onOpenVersionHistory,
                    variant = VeyloButtonVariant.OUTLINE,
                    leadingIcon = VeyloUpdateIcons.History,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.border)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.update_auto_check_optional_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.foreground
                    )
                    Text(
                        text = stringResource(R.string.update_auto_check_optional_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedForeground
                    )
                }
                VeyloUpdateSwitch(
                    checked = evaluation.autoCheckOptionalUpdates,
                    onCheckedChange = onAutoCheckOptionalChange
                )
            }
        }
    }
}

@Composable
private fun UpdateInfoRow(
    label: String,
    value: String,
    monospace: Boolean,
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
            color = colors.mutedForeground,
            modifier = Modifier.weight(0.48f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (monospace) FontFamily.Monospace else MaterialTheme.typography.bodySmall.fontFamily,
                fontWeight = FontWeight.Medium
            ),
            color = colors.foreground,
            modifier = Modifier.weight(0.52f)
        )
    }
}
