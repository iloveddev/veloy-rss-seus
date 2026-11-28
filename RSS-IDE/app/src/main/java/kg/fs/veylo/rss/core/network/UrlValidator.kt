package kg.fs.veylo.rss.core.network

import java.net.URI

data class NormalizedSubscriptionTarget(
    val username: String,
    val profileUrl: String,
    val rssUrl: String
)

object UrlValidator {

    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9._-]{1,64}$")

    /**
     * Normalizes supported manual subscription inputs:
     * - "ilove"
     * - "@ilove"
     * - "https://s.eus/ilove"
     * - "https://s.eus/ilove/feed.xml"
     *
     * Strictly allows only verified https://s.eus/{username}/feed.xml targets in v1.
     */
    fun normalizeSubscriptionInput(rawInput: String): NormalizedSubscriptionTarget? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.length > 256) return null

        val extractedUsername = when {
            trimmed.startsWith("https://", ignoreCase = true) -> {
                val uri = runCatching { URI(trimmed).normalize() }.getOrNull() ?: return null
                if (!uri.scheme.equals("https", ignoreCase = true)) return null
                if (!uri.host.equals(NetworkConfig.SEUS_HOST, ignoreCase = true)) return null
                if (uri.port != -1 && uri.port != 443) return null
                if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null

                val pathSegments = (uri.path ?: "").split('/').filter { it.isNotEmpty() }
                when (pathSegments.size) {
                    1 -> pathSegments[0].removePrefix("@")
                    2 -> if (pathSegments[1].equals("feed.xml", ignoreCase = true)) {
                        pathSegments[0].removePrefix("@")
                    } else {
                        return null
                    }
                    else -> return null
                }
            }
            trimmed.contains("://") || trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('?') -> {
                return null
            }
            else -> trimmed.removePrefix("@")
        }

        return fromUsername(extractedUsername)
    }

    fun fromUsername(rawUsername: String): NormalizedSubscriptionTarget? {
        val normalized = rawUsername.trim().removePrefix("@").lowercase()
        if (!USERNAME_REGEX.matches(normalized)) return null
        if (normalized == "." || normalized == ".." || normalized.contains("..")) return null
        val reservedPaths = setOf("api", "oauth", "en", "docs", "post", "badges", "external", ".well-known")
        if (normalized in reservedPaths) return null

        return NormalizedSubscriptionTarget(
            username = normalized,
            profileUrl = "${NetworkConfig.SEUS_ORIGIN}/$normalized",
            rssUrl = "${NetworkConfig.SEUS_ORIGIN}/$normalized/feed.xml"
        )
    }

    fun isSafeExternalHttpUrl(url: String?): Boolean {
        val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return runCatching {
            val uri = URI(trimmed).normalize()
            val scheme = uri.scheme?.lowercase()
            (scheme == "https" || scheme == "http") &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        }.getOrDefault(false)
    }
}
