package kg.fs.veylo.rss.update.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Isolated persistent cache for GitHub Release & unversioned.json responses, ETags,
 * check timestamps, and optional-update preferences. Stored separately from
 * rss_ide_settings, rss_ide.db, and OAuth secure storage.
 */
class UpdateCacheStore(
    context: Context,
    prefsOverride: SharedPreferences? = null
) {
    private val prefs: SharedPreferences = prefsOverride
        ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isCacheValid(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val lastAttempt = getLastCheckedAtMillis() ?: return false
        return (nowMillis - lastAttempt) in 0 until CACHE_TTL_MILLIS
    }

    fun getLastCheckedAtMillis(): Long? {
        val v = prefs.getLong(KEY_LAST_CHECKED_AT, -1L)
        return if (v > 0L) v else null
    }

    fun getLastValidCheckAtMillis(): Long? {
        val v = prefs.getLong(KEY_LAST_VALID_CHECK_AT, -1L)
        return if (v > 0L) v else null
    }

    fun getCachedReleaseJson(): String? = prefs.getString(KEY_RELEASE_JSON, null)
    fun getCachedReleaseEtag(): String? = prefs.getString(KEY_RELEASE_ETAG, null)

    fun getCachedPolicyJson(): String? = prefs.getString(KEY_POLICY_JSON, null)
    fun getCachedPolicyEtag(): String? = prefs.getString(KEY_POLICY_ETAG, null)

    fun isAutoCheckOptionalUpdatesEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_CHECK_OPTIONAL, true)

    fun setAutoCheckOptionalUpdatesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_OPTIONAL, enabled).apply()
    }

    fun getDismissedOptionalTag(): String? = prefs.getString(KEY_DISMISSED_OPTIONAL_TAG, null)

    fun dismissOptionalTag(tagName: String) {
        prefs.edit().putString(KEY_DISMISSED_OPTIONAL_TAG, tagName).apply()
    }

    fun clearDismissedOptionalTag() {
        prefs.edit().remove(KEY_DISMISSED_OPTIONAL_TAG).apply()
    }

    fun saveReleaseCache(json: String, etag: String?) {
        prefs.edit()
            .putString(KEY_RELEASE_JSON, json)
            .apply {
                if (!etag.isNullOrBlank()) putString(KEY_RELEASE_ETAG, etag)
            }
            .apply()
    }

    fun savePolicyCache(json: String, etag: String?) {
        prefs.edit()
            .putString(KEY_POLICY_JSON, json)
            .apply {
                if (!etag.isNullOrBlank()) putString(KEY_POLICY_ETAG, etag)
            }
            .apply()
    }

    fun recordCheckTimestamps(checkedAtMillis: Long, succeeded: Boolean) {
        prefs.edit().apply {
            putLong(KEY_LAST_CHECKED_AT, checkedAtMillis)
            if (succeeded) {
                putLong(KEY_LAST_VALID_CHECK_AT, checkedAtMillis)
            }
        }.apply()
    }

    companion object {
        const val PREFS_NAME = "veylo_update_cache"
        const val CACHE_TTL_MILLIS = 15L * 60L * 1000L

        private const val KEY_LAST_CHECKED_AT = "last_checked_at_ms"
        private const val KEY_LAST_VALID_CHECK_AT = "last_valid_check_at_ms"
        private const val KEY_RELEASE_JSON = "release_json"
        private const val KEY_RELEASE_ETAG = "release_etag"
        private const val KEY_POLICY_JSON = "policy_json"
        private const val KEY_POLICY_ETAG = "policy_etag"
        private const val KEY_AUTO_CHECK_OPTIONAL = "auto_check_optional_updates"
        private const val KEY_DISMISSED_OPTIONAL_TAG = "dismissed_optional_tag"
    }
}
