package kg.fs.veylo.rss.core.utils

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import kg.fs.veylo.rss.domain.AppLanguage
import java.util.Locale

object LocaleHelper {

    private const val PREFS_NAME = "veylo_locale_prefs"
    private const val KEY_APP_LANGUAGE = "app_language_tag"

    fun getPersistedLanguageSync(context: Context): AppLanguage {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_APP_LANGUAGE, null)
        return AppLanguage.fromTag(saved) ?: AppLanguage.detectFromLocale(Locale.getDefault())
    }

    fun persistLanguageSync(context: Context, language: AppLanguage) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_APP_LANGUAGE, language.tag).apply()
    }

    fun wrapContextWithLocale(context: Context, language: AppLanguage): Context {
        val locale = language.toJavaLocale()
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    fun localizedApplicationContext(context: Context): Context {
        val lang = getPersistedLanguageSync(context)
        return wrapContextWithLocale(context.applicationContext, lang)
    }
}
