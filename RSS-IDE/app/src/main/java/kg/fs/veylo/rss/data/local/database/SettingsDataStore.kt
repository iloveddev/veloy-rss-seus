package kg.fs.veylo.rss.data.local.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kg.fs.veylo.rss.core.security.LogRedactor
import kg.fs.veylo.rss.domain.CacheRetention
import kg.fs.veylo.rss.domain.GlassIntensity
import kg.fs.veylo.rss.domain.SyncInterval
import kg.fs.veylo.rss.domain.TextSizePreset
import kg.fs.veylo.rss.domain.ThemeMode
import kg.fs.veylo.rss.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rss_ide_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val GLASS_INTENSITY = stringPreferencesKey("glass_intensity")
        val REDUCED_ANIMATIONS = booleanPreferencesKey("reduced_animations")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val TEXT_SIZE_PRESET = stringPreferencesKey("text_size_preset")
        val PROFILE_EFFECTS = booleanPreferencesKey("profile_effects")
        val SYNC_INTERVAL = stringPreferencesKey("sync_interval")
        val CACHE_RETENTION = stringPreferencesKey("cache_retention")
        val AUTO_LOAD_IMAGES = booleanPreferencesKey("auto_load_images")
        val WIFI_ONLY_MEDIA = booleanPreferencesKey("wifi_only_media")
        val GLOBAL_NOTIFICATIONS = booleanPreferencesKey("global_notifications")
        val NOTIFICATION_PREVIEWS = booleanPreferencesKey("notification_previews")
        val NOTIFICATION_GROUPING = booleanPreferencesKey("notification_grouping")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_account_id")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val LAST_SAFE_ERROR = stringPreferencesKey("last_safe_error")
        val NOTIF_RATIONALE_SHOWN = booleanPreferencesKey("notif_rationale_shown")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
            glassEnabled = prefs[Keys.GLASS_ENABLED] ?: true,
            glassIntensity = prefs[Keys.GLASS_INTENSITY]?.let { runCatching { GlassIntensity.valueOf(it) }.getOrNull() } ?: GlassIntensity.MEDIUM,
            reducedAnimations = prefs[Keys.REDUCED_ANIMATIONS] ?: false,
            performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
            textSizePreset = prefs[Keys.TEXT_SIZE_PRESET]?.let { runCatching { TextSizePreset.valueOf(it) }.getOrNull() } ?: TextSizePreset.DEFAULT,
            profileEffectsEnabled = prefs[Keys.PROFILE_EFFECTS] ?: true,
            syncInterval = prefs[Keys.SYNC_INTERVAL]?.let { runCatching { SyncInterval.valueOf(it) }.getOrNull() } ?: SyncInterval.MINUTES_15,
            cacheRetention = prefs[Keys.CACHE_RETENTION]?.let { runCatching { CacheRetention.valueOf(it) }.getOrNull() } ?: CacheRetention.DAYS_30,
            autoLoadImages = prefs[Keys.AUTO_LOAD_IMAGES] ?: true,
            wifiOnlyMedia = prefs[Keys.WIFI_ONLY_MEDIA] ?: false,
            globalNotificationsEnabled = prefs[Keys.GLOBAL_NOTIFICATIONS] ?: true,
            notificationPreviewsEnabled = prefs[Keys.NOTIFICATION_PREVIEWS] ?: true,
            notificationGroupingEnabled = prefs[Keys.NOTIFICATION_GROUPING] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    val activeAccountIdFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_ACCOUNT_ID] ?: GUEST_ACCOUNT_ID
    }

    val lastSyncTimestampFlow: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_TIMESTAMP]
    }

    val lastSafeErrorFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SAFE_ERROR]
    }

    suspend fun getActiveAccountId(): String = activeAccountIdFlow.first()

    suspend fun setActiveAccountId(accountId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_ACCOUNT_ID] = accountId }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLASS_ENABLED] = enabled }
    }

    suspend fun setGlassIntensity(intensity: GlassIntensity) {
        context.dataStore.edit { it[Keys.GLASS_INTENSITY] = intensity.name }
    }

    suspend fun setReducedAnimations(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_ANIMATIONS] = enabled }
    }

    suspend fun setPerformanceMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PERFORMANCE_MODE] = enabled }
    }

    suspend fun setTextSizePreset(preset: TextSizePreset) {
        context.dataStore.edit { it[Keys.TEXT_SIZE_PRESET] = preset.name }
    }

    suspend fun setProfileEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PROFILE_EFFECTS] = enabled }
    }

    suspend fun setSyncInterval(interval: SyncInterval) {
        context.dataStore.edit { it[Keys.SYNC_INTERVAL] = interval.name }
    }

    suspend fun setCacheRetention(retention: CacheRetention) {
        context.dataStore.edit { it[Keys.CACHE_RETENTION] = retention.name }
    }

    suspend fun setAutoLoadImages(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LOAD_IMAGES] = enabled }
    }

    suspend fun setWifiOnlyMedia(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY_MEDIA] = enabled }
    }

    suspend fun setGlobalNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLOBAL_NOTIFICATIONS] = enabled }
    }

    suspend fun setNotificationPreviews(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_PREVIEWS] = enabled }
    }

    suspend fun setNotificationGrouping(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_GROUPING] = enabled }
    }

    suspend fun recordSyncStatus(timestampMillis: Long, safeError: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestampMillis
            if (safeError != null) {
                prefs[Keys.LAST_SAFE_ERROR] = LogRedactor.redact(safeError)
            } else {
                prefs.remove(Keys.LAST_SAFE_ERROR)
            }
        }
    }

    suspend fun hasShownNotificationRationale(): Boolean {
        return context.dataStore.data.first()[Keys.NOTIF_RATIONALE_SHOWN] ?: false
    }

    suspend fun markNotificationRationaleShown() {
        context.dataStore.edit { it[Keys.NOTIF_RATIONALE_SHOWN] = true }
    }

    companion object {
        const val GUEST_ACCOUNT_ID = "guest"
    }
}
