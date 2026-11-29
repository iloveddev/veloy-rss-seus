package kg.fs.veylo.rss.domain

import java.util.Locale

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

enum class AppLanguage(
    val tag: String,
    val displayLabel: String,
    val legalCode: String,
    val myMemoryCode: String,
    val usesEnglishLegalFallback: Boolean
) {
    ES(
        tag = "es",
        displayLabel = "Español",
        legalCode = "es",
        myMemoryCode = "es",
        usesEnglishLegalFallback = false
    ),
    JA(
        tag = "ja",
        displayLabel = "日本語",
        legalCode = "jp",
        myMemoryCode = "ja",
        usesEnglishLegalFallback = false
    ),
    ZH_HANS(
        tag = "zh-Hans",
        displayLabel = "简体中文",
        legalCode = "cn",
        myMemoryCode = "zh-CN",
        usesEnglishLegalFallback = false
    ),
    IT(
        tag = "it",
        displayLabel = "Italiano",
        legalCode = "en",
        myMemoryCode = "it",
        usesEnglishLegalFallback = true
    ),
    KO(
        tag = "ko",
        displayLabel = "한국어",
        legalCode = "en",
        myMemoryCode = "ko",
        usesEnglishLegalFallback = true
    ),
    EN(
        tag = "en",
        displayLabel = "English",
        legalCode = "en",
        myMemoryCode = "en",
        usesEnglishLegalFallback = false
    );

    fun toJavaLocale(): Locale = when (this) {
        ES -> Locale("es")
        JA -> Locale.JAPANESE
        ZH_HANS -> Locale.SIMPLIFIED_CHINESE
        IT -> Locale.ITALIAN
        KO -> Locale.KOREAN
        EN -> Locale.ENGLISH
    }

    companion object {
        fun fromTag(rawTag: String?): AppLanguage? {
            if (rawTag.isNullOrBlank()) return null
            val normalized = rawTag.trim().lowercase()
            return when {
                normalized == "es" || normalized.startsWith("es-") -> ES
                normalized == "ja" || normalized == "jp" || normalized.startsWith("ja-") -> JA
                normalized == "zh-hans" || normalized == "zh-cn" || normalized == "zh_cn" || normalized == "zh" || normalized.startsWith("zh-hans") -> ZH_HANS
                normalized == "it" || normalized.startsWith("it-") -> IT
                normalized == "ko" || normalized.startsWith("ko-") -> KO
                normalized == "en" || normalized.startsWith("en-") -> EN
                else -> entries.firstOrNull { it.name.equals(rawTag, ignoreCase = true) }
            }
        }

        fun detectFromLocale(locale: Locale?): AppLanguage {
            val lang = locale?.language?.trim()?.lowercase().orEmpty()
            if (lang.isEmpty()) return ES
            return when (lang) {
                "es" -> ES
                "ja" -> JA
                "zh" -> ZH_HANS
                "it" -> IT
                "ko" -> KO
                "en" -> EN
                else -> EN
            }
        }
    }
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
    val onboardingCompleted: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ES
)
