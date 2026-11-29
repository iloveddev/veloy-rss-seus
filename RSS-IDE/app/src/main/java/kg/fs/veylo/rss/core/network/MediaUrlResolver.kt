package kg.fs.veylo.rss.core.network

import java.net.URI

object MediaUrlResolver {

    /**
     * Resolves a relative media path (e.g. "0f/a7/.../avatar.webp") or already-absolute HTTPS URL
     * against https://media.s.eus/, preventing path traversal and unsafe schemes.
     */
    fun resolve(rawPathOrUrl: String?): String? {
        val trimmed = rawPathOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = trimmed.lowercase()

        if (lower.startsWith("javascript:") ||
            lower.startsWith("data:") ||
            lower.startsWith("vbscript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("content:") ||
            lower.startsWith("http://")
        ) {
            return null
        }

        if (lower.startsWith("https://")) {
            return runCatching {
                val uri = URI(trimmed)
                if (uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank() &&
                    uri.userInfo == null
                ) {
                    uri.normalize().toString()
                } else {
                    null
                }
            }.getOrNull()
        }

        if (trimmed.startsWith("//")) {
            return null
        }

        val cleaned = trimmed.trimStart('/')
        if (cleaned.isEmpty() || cleaned.contains("..") || cleaned.contains('\\') || cleaned.contains('@')) {
            return null
        }

        val segments = cleaned.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) {
            return null
        }

        return runCatching {
            val resolved = URI(NetworkConfig.MEDIA_CDN_ORIGIN).resolve(cleaned).normalize()
            if (resolved.scheme == "https" && resolved.host == "media.s.eus") {
                resolved.toString()
            } else {
                null
            }
        }.getOrNull()
    }

    fun resolveMediaUrl(rawPathOrUrl: String?): String? = resolve(rawPathOrUrl)

    /**
     * Resolves a relative URL from RSS/HTML content against https://s.eus, rejecting unsafe schemes.
     */
    fun resolveSeusWebUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") ||
            lower.startsWith("vbscript:") ||
            lower.startsWith("data:") ||
            lower.startsWith("file:") ||
            lower.startsWith("intent:")
        ) {
            return null
        }
        return runCatching {
            val base = URI(NetworkConfig.SEUS_ORIGIN)
            val resolved = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                URI(trimmed).normalize()
            } else if (trimmed.startsWith("//")) {
                URI("https:$trimmed").normalize()
            } else {
                base.resolve(trimmed).normalize()
            }
            val scheme = resolved.scheme?.lowercase()
            if ((scheme == "https" || scheme == "http") &&
                !resolved.host.isNullOrBlank() &&
                resolved.userInfo == null
            ) {
                resolved.toString()
            } else {
                null
            }
        }.getOrNull()
    }
}
