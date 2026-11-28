package kg.fs.veylo.rss.navigation

import android.net.Uri

object AppRoutes {
    const val ONBOARDING = "onboarding"
    const val FEED = "feed"
    const val EXPLORE = "explore"
    const val FOLLOWING = "following"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val DIAGNOSTICS = "diagnostics"

    const val ARG_USERNAME = "username"
    const val PUBLIC_PROFILE_PATTERN = "public_profile/{$ARG_USERNAME}"
    fun publicProfile(username: String): String =
        "public_profile/${Uri.encode(username.trim().lowercase())}"

    const val ARG_PUBLICATION_ID = "publicationId"
    const val PUBLICATION_DETAIL_PATTERN = "publication/{$ARG_PUBLICATION_ID}"
    fun publicationDetail(publicationId: String): String =
        "publication/${Uri.encode(publicationId)}"
}
