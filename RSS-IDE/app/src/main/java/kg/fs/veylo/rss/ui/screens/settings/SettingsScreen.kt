package kg.fs.veylo.rss.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.AccountProfile
import kg.fs.veylo.rss.domain.AppLanguage
import kg.fs.veylo.rss.domain.CacheRetention
import kg.fs.veylo.rss.domain.GlassIntensity
import kg.fs.veylo.rss.domain.SyncInterval
import kg.fs.veylo.rss.domain.TextSizePreset
import kg.fs.veylo.rss.domain.ThemeMode
import kg.fs.veylo.rss.domain.UserSettings
import kg.fs.veylo.rss.sync.WorkStateCode
import kg.fs.veylo.rss.ui.screens.diagnostics.DiagnosticsSnapshot
import kg.fs.veylo.rss.ui.screens.diagnostics.formatDeliveryStatusLabel
import kg.fs.veylo.rss.ui.theme.GlassPill
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LiquidGlassDialog
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.update.domain.UpdateEvaluation
import kg.fs.veylo.rss.update.ui.UpdatesSettingsSection

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    account: AccountProfile?,
    diagnosticsSnapshot: DiagnosticsSnapshot,
    onBack: () -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onGlassEnabledChange: (Boolean) -> Unit,
    onGlassIntensityChange: (GlassIntensity) -> Unit,
    onReducedAnimationsChange: (Boolean) -> Unit,
    onPerformanceModeChange: (Boolean) -> Unit,
    onTextSizeChange: (TextSizePreset) -> Unit,
    onProfileEffectsChange: (Boolean) -> Unit,
    onSyncIntervalChange: (SyncInterval) -> Unit,
    onRefreshAll: () -> Unit,
    onCacheRetentionChange: (CacheRetention) -> Unit,
    onAutoLoadImagesChange: (Boolean) -> Unit,
    onWifiOnlyMediaChange: (Boolean) -> Unit,
    onClearPostsCache: () -> Unit,
    onClearImageCache: () -> Unit,
    onGlobalNotificationsChange: (Boolean) -> Unit,
    onNotifPreviewsChange: (Boolean) -> Unit,
    onNotifGroupingChange: (Boolean) -> Unit,
    onManagePerSubNotifications: () -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRunManualSyncCheck: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSignIn: () -> Unit,
    onOpenAppLinkSettings: () -> Unit,
    onPasteCallbackUrl: () -> Unit,
    onRefreshProfile: () -> Unit,
    onSignOut: (Boolean) -> Unit,
    onImportGuestSubscriptions: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenUrl: (String) -> Unit,
    updateEvaluation: UpdateEvaluation,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: () -> Unit,
    onOpenVersionHistory: () -> Unit,
    onAutoCheckOptionalUpdatesChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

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
                    text = stringResource(R.string.settings_title),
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language selector in Veylo Glass style
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_language)) {
                    Text(
                        text = stringResource(R.string.settings_language_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.appLanguage == lang
                            GlassPill(
                                selected = selected,
                                onClick = { onAppLanguageChange(lang) },
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = lang.displayLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_translation_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // Appearance
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            val label = when (mode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                ThemeMode.AMOLED -> stringResource(R.string.settings_theme_amoled)
                            }
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ThemeMode.entries.size,
                                    baseShape = RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_dynamic_colors),
                        checked = settings.dynamicColors,
                        onCheckedChange = onDynamicColorsChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_glass_enabled),
                        checked = settings.glassEnabled,
                        onCheckedChange = onGlassEnabledChange
                    )

                    if (settings.glassEnabled) {
                        Text(
                            text = stringResource(R.string.settings_glass_intensity),
                            style = MaterialTheme.typography.labelLarge
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            GlassIntensity.entries.forEachIndexed { idx, level ->
                                val label = when (level) {
                                    GlassIntensity.LOW -> stringResource(R.string.settings_glass_low)
                                    GlassIntensity.MEDIUM -> stringResource(R.string.settings_glass_medium)
                                    GlassIntensity.HIGH -> stringResource(R.string.settings_glass_high)
                                }
                                SegmentedButton(
                                    selected = settings.glassIntensity == level,
                                    onClick = { onGlassIntensityChange(level) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = GlassIntensity.entries.size,
                                        baseShape = RoundedCornerShape(8.dp)
                                    )
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_reduced_animations),
                        checked = settings.reducedAnimations,
                        onCheckedChange = onReducedAnimationsChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_performance_mode),
                        subtitle = stringResource(R.string.settings_performance_mode_desc),
                        checked = settings.performanceMode,
                        onCheckedChange = onPerformanceModeChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_profile_effects),
                        checked = settings.profileEffectsEnabled,
                        onCheckedChange = onProfileEffectsChange
                    )

                    Text(
                        text = stringResource(R.string.settings_text_size),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        TextSizePreset.entries.forEachIndexed { idx, preset ->
                            val label = when (preset) {
                                TextSizePreset.COMPACT -> stringResource(R.string.settings_text_small)
                                TextSizePreset.DEFAULT -> stringResource(R.string.settings_text_normal)
                                TextSizePreset.LARGE -> stringResource(R.string.settings_text_large)
                            }
                            SegmentedButton(
                                selected = settings.textSizePreset == preset,
                                onClick = { onTextSizeChange(preset) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = TextSizePreset.entries.size,
                                    baseShape = RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            // Feed & Sync
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_feed)) {
                    Text(
                        text = stringResource(R.string.settings_sync_interval),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SyncInterval.entries.forEach { interval ->
                        val label = when (interval) {
                            SyncInterval.MINUTES_15 -> stringResource(R.string.settings_sync_15m)
                            SyncInterval.MINUTES_30 -> stringResource(R.string.settings_sync_30m)
                            SyncInterval.HOUR_1 -> stringResource(R.string.settings_sync_1h)
                            SyncInterval.HOURS_3 -> stringResource(R.string.settings_sync_3h)
                            SyncInterval.MANUAL_ONLY -> stringResource(R.string.settings_sync_manual)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSyncIntervalChange(interval) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            RadioButton(
                                selected = settings.syncInterval == interval,
                                onClick = { onSyncIntervalChange(interval) }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_sync_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )

                    Text(
                        text = stringResource(R.string.settings_cache_retention),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        CacheRetention.entries.forEachIndexed { idx, retention ->
                            val label = when (retention) {
                                CacheRetention.DAYS_7 -> stringResource(R.string.settings_cache_7d)
                                CacheRetention.DAYS_30 -> stringResource(R.string.settings_cache_30d)
                                CacheRetention.UNLIMITED -> stringResource(R.string.settings_cache_unlimited)
                            }
                            SegmentedButton(
                                selected = settings.cacheRetention == retention,
                                onClick = { onCacheRetentionChange(retention) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = CacheRetention.entries.size,
                                    baseShape = RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_auto_images),
                        checked = settings.autoLoadImages,
                        onCheckedChange = onAutoLoadImagesChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_wifi_only_media),
                        checked = settings.wifiOnlyMedia,
                        onCheckedChange = onWifiOnlyMediaChange
                    )

                    SettingsActionRow(
                        title = stringResource(R.string.settings_refresh_all),
                        onClick = onRefreshAll
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_clear_posts_cache),
                        onClick = onClearPostsCache
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_clear_image_cache),
                        onClick = onClearImageCache
                    )
                }
            }

            // Notifications + inline Notification Diagnostics
            item {
                val workLabel = when (diagnosticsSnapshot.workStateCode) {
                    WorkStateCode.SCHEDULED -> stringResource(R.string.diag_work_scheduled)
                    WorkStateCode.RUNNING -> stringResource(R.string.diag_work_running)
                    WorkStateCode.SUCCEEDED -> stringResource(R.string.diag_work_succeeded)
                    WorkStateCode.WAITING_NETWORK -> stringResource(R.string.diag_work_waiting_network)
                    WorkStateCode.MANUAL_ONLY -> stringResource(R.string.diag_work_manual_only)
                    WorkStateCode.FAILED -> stringResource(R.string.diag_work_failed)
                    WorkStateCode.NOT_SCHEDULED -> stringResource(R.string.diag_work_not_scheduled)
                }

                SettingsSectionCard(title = stringResource(R.string.settings_section_notifications)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_global_notifications),
                        checked = settings.globalNotificationsEnabled,
                        onCheckedChange = onGlobalNotificationsChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_notif_previews),
                        checked = settings.notificationPreviewsEnabled,
                        onCheckedChange = onNotifPreviewsChange
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_notif_grouping),
                        checked = settings.notificationGroupingEnabled,
                        onCheckedChange = onNotifGroupingChange
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_manage_subs_notif),
                        onClick = onManagePerSubNotifications
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_system_notif),
                        onClick = onOpenSystemNotificationSettings
                    )

                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.settings_notif_diag_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )

                    NotificationDiagSummaryRow(
                        label = stringResource(R.string.diagnostics_notif_perm),
                        value = if (diagnosticsSnapshot.notificationPermissionGranted) {
                            stringResource(R.string.diagnostics_granted)
                        } else {
                            stringResource(R.string.diagnostics_denied)
                        }
                    )
                    NotificationDiagSummaryRow(
                        label = stringResource(R.string.diagnostics_notif_channel_posts),
                        value = if (diagnosticsSnapshot.postsChannelEnabled) {
                            stringResource(R.string.diagnostics_enabled)
                        } else {
                            stringResource(R.string.diagnostics_disabled)
                        }
                    )
                    NotificationDiagSummaryRow(
                        label = stringResource(R.string.diagnostics_work_status),
                        value = workLabel
                    )
                    NotificationDiagSummaryRow(
                        label = stringResource(R.string.diagnostics_last_success_sync),
                        value = diagnosticsSnapshot.lastSuccessfulSyncTimestamp?.let {
                            DateTimeUtils.formatCompactLocal(it)
                        } ?: stringResource(R.string.following_never_synced)
                    )
                    NotificationDiagSummaryRow(
                        label = stringResource(R.string.diagnostics_notif_last_delivery),
                        value = formatDeliveryStatusLabel(diagnosticsSnapshot.lastNotificationDeliveryStatus)
                    )

                    if (!diagnosticsSnapshot.notificationPermissionGranted) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.notifications_enable_permission_action))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRunManualSyncCheck,
                            enabled = !diagnosticsSnapshot.isSyncingNow,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.diagnostics_run_sync_short),
                                color = scheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        OutlinedButton(
                            onClick = onSendTestNotification,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_send_test_short),
                                color = scheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Account
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_section_account)) {
                    val accountLabel = if (account == null || account.isGuest) {
                        stringResource(R.string.profile_guest_title)
                    } else {
                        "${account.displayName} (@${account.username.orEmpty()})"
                    }
                    Text(
                        text = "${stringResource(R.string.settings_current_account)}: $accountLabel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (account == null || account.isGuest) {
                        Button(
                            onClick = onSignIn,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.profile_sign_in_cta))
                        }
                        SettingsActionRow(
                            title = stringResource(R.string.auth_paste_callback_cta),
                            onClick = onPasteCallbackUrl
                        )
                    } else {
                        SettingsActionRow(
                            title = stringResource(R.string.settings_refresh_profile),
                            onClick = onRefreshProfile
                        )
                        SettingsActionRow(
                            title = stringResource(R.string.settings_import_guest),
                            onClick = onImportGuestSubscriptions
                        )
                        SettingsActionRow(
                            title = stringResource(R.string.settings_clear_local_data),
                            onClick = onClearPostsCache
                        )
                        SettingsActionRow(
                            title = stringResource(R.string.profile_sign_out),
                            onClick = { showSignOutDialog = true }
                        )
                    }
                    SettingsActionRow(
                        title = stringResource(R.string.auth_open_applink_settings),
                        onClick = onOpenAppLinkSettings
                    )
                }
            }

            // Updates (Veylo Version Control)
            item {
                UpdatesSettingsSection(
                    evaluation = updateEvaluation,
                    onCheckForUpdates = onCheckForUpdates,
                    onUpdateNow = onUpdateNow,
                    onOpenVersionHistory = onOpenVersionHistory,
                    onAutoCheckOptionalChange = onAutoCheckOptionalUpdatesChange
                )
            }

            // About, Legal & Diagnostics
            item {
                val activeLanguage = settings.appLanguage
                SettingsSectionCard(title = stringResource(R.string.settings_section_about)) {
                    Text(
                        text = "${stringResource(R.string.app_name)} · ${stringResource(R.string.settings_about_version, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.developer_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_about_attribution),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    SettingsActionRow(
                        title = "veylo.fs.kg",
                        onClick = { onOpenUrl(NetworkConfig.WEBSITE_URL) }
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.onboarding_privacy),
                        onClick = { onOpenUrl(NetworkConfig.legalPrivacyUrl(activeLanguage)) }
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.onboarding_terms),
                        onClick = { onOpenUrl(NetworkConfig.legalTermsUrl(activeLanguage)) }
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.onboarding_conditions),
                        onClick = { onOpenUrl(NetworkConfig.legalConditionsUrl(activeLanguage)) }
                    )
                    if (activeLanguage.usesEnglishLegalFallback) {
                        Text(
                            text = stringResource(R.string.legal_english_fallback_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    SettingsActionRow(
                        title = stringResource(R.string.settings_about_licenses),
                        onClick = { showLicensesDialog = true }
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_diagnostics),
                        onClick = onOpenDiagnostics
                    )
                }
            }
        }
    }

    if (showLicensesDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text(stringResource(R.string.settings_about_licenses)) },
            text = {
                Text(
                    text = stringResource(R.string.settings_licenses_body),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showSignOutDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_body)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(false)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.profile_sign_out_keep))
                    }
                    OutlinedButton(
                        onClick = {
                            showSignOutDialog = false
                            onSignOut(true)
                        },
                        shape = RoundedCornerShape(14.dp),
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
private fun NotificationDiagSummaryRow(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(0.55f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            modifier = Modifier.weight(0.45f)
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant
        )
    }
}
