package kg.fs.veylo.rss.domain

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

enum class GlassIntensity {
    LOW,
    MEDIUM,
    HIGH
}

enum class TextSizePreset(val scaleMultiplier: Float) {
    COMPACT(0.92f),
    DEFAULT(1.0f),
    LARGE(1.14f)
}

enum class SyncInterval(val minutes: Long) {
    MINUTES_15(15L),
    MINUTES_30(30L),
    HOUR_1(60L),
    HOURS_3(180L),
    MANUAL_ONLY(0L)
}

enum class CacheRetention(val days: Int?) {
    DAYS_7(7),
    DAYS_30(30),
    UNLIMITED(null)
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColors: Boolean = false,
    val glassEnabled: Boolean = true,
    val glassIntensity: GlassIntensity = GlassIntensity.MEDIUM,
    val reducedAnimations: Boolean = false,
    val performanceMode: Boolean = false,
    val textSizePreset: TextSizePreset = TextSizePreset.DEFAULT,
    val profileEffectsEnabled: Boolean = true,
    val syncInterval: SyncInterval = SyncInterval.MINUTES_15,
    val cacheRetention: CacheRetention = CacheRetention.DAYS_30,
    val autoLoadImages: Boolean = true,
    val wifiOnlyMedia: Boolean = false,
    val globalNotificationsEnabled: Boolean = true,
    val notificationPreviewsEnabled: Boolean = true,
    val notificationGroupingEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false
)
