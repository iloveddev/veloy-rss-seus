package kg.fs.veylo.rss.update.domain

/**
 * Numeric dot-separated semantic version comparator supporting optional leading 'v'/'V'
 * and strictly numeric comparison per segment (e.g., 1.1.10 > 1.1.9).
 */
data class SemanticVersion(
    val segments: List<Long>,
    val normalizedString: String,
    val preReleaseSuffix: String? = null
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        val maxLen = maxOf(segments.size, other.segments.size)
        for (i in 0 until maxLen) {
            val a = segments.getOrElse(i) { 0L }
            val b = other.segments.getOrElse(i) { 0L }
            if (a != b) return a.compareTo(b)
        }
        if (preReleaseSuffix == null && other.preReleaseSuffix != null) return 1
        if (preReleaseSuffix != null && other.preReleaseSuffix == null) return -1
        return 0
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SemanticVersion) return false
        return compareTo(other) == 0 && preReleaseSuffix == other.preReleaseSuffix
    }

    override fun hashCode(): Int {
        val trimmed = segments.dropLastWhile { it == 0L }
        return 31 * trimmed.hashCode() + (preReleaseSuffix?.hashCode() ?: 0)
    }

    companion object {
        fun normalizeTag(raw: String?): String {
            return raw.orEmpty().trim().removePrefix("v").removePrefix("V").trim()
        }

        fun parse(raw: String?): SemanticVersion? {
            val cleaned = normalizeTag(raw)
            if (cleaned.isEmpty()) return null
            val withoutBuild = cleaned.substringBefore('+')
            val dashIndex = withoutBuild.indexOf('-')
            val numericPart = if (dashIndex >= 0) withoutBuild.substring(0, dashIndex) else withoutBuild
            val suffix = if (dashIndex >= 0) withoutBuild.substring(dashIndex + 1).takeIf { it.isNotBlank() } else null

            val parts = numericPart.split('.')
            if (parts.isEmpty() || parts.any { it.isEmpty() || !it.all(Char::isDigit) }) {
                return null
            }
            val numbers = parts.mapNotNull { it.toLongOrNull() }
            if (numbers.size != parts.size) return null
            return SemanticVersion(
                segments = numbers,
                normalizedString = numbers.joinToString("."),
                preReleaseSuffix = suffix
            )
        }
    }
}

data class InstalledAppVersion(
    val packageName: String,
    val versionName: String,
    val versionCode: Long
)

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256Digest: String? = null,
    val contentType: String? = null
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val name: String,
    val body: String,
    val publishedAt: String?,
    val htmlUrl: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val assets: List<GitHubReleaseAsset>
)

data class DisabledVersionEntry(
    val version: String? = null,
    val versionCode: Long? = null,
    val reason: String? = null
)

data class ObsoleteVersionPolicy(
    val schemaVersion: Int,
    val minimumVersionCode: Long,
    val disabledVersions: List<DisabledVersionEntry>
)

enum class UpdateStatus {
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    OBSOLETE_BLOCKED,
    DEV_AHEAD,
    OFFLINE
}

enum class SupportStatus {
    SUPPORTED,
    OBSOLETE,
    UNKNOWN_OFFLINE
}

data class UpdateEvaluation(
    val status: UpdateStatus,
    val supportStatus: SupportStatus,
    val installedVersion: InstalledAppVersion,
    val latestRelease: GitHubReleaseInfo? = null,
    val selectedApkAsset: GitHubReleaseAsset? = null,
    val checksumAsset: GitHubReleaseAsset? = null,
    val blockReason: String? = null,
    val matchedByMinimumCode: Boolean = false,
    val hasCompatibleResolveApk: Boolean = false,
    val noCompatibleApkReason: String? = null,
    val checkedAtMillis: Long? = null,
    val lastValidCheckAtMillis: Long? = null,
    val isChecking: Boolean = false,
    val isFromCache: Boolean = false,
    val isOfflineError: Boolean = false,
    val shouldShowOptionalPrompt: Boolean = false,
    val autoCheckOptionalUpdates: Boolean = true,
    val errorDetail: String? = null
)

enum class ApkDownloadPhase {
    IDLE,
    DOWNLOADING,
    VERIFYING_CHECKSUM,
    VERIFYING_PACKAGE,
    PERMISSION_REQUIRED,
    READY_TO_INSTALL,
    INSTALLER_LAUNCHED,
    CANCELLED,
    FAILED
}

enum class ApkVerificationFailure {
    NETWORK_ERROR,
    NO_COMPATIBLE_APK,
    SHA256_MISMATCH,
    PACKAGE_NAME_MISMATCH,
    VERSION_NOT_HIGHER,
    SIGNATURE_MISMATCH,
    DOWNLOADED_VERSION_BLOCKED,
    CORRUPT_APK,
    INSTALLER_LAUNCH_FAILED
}

data class ApkDownloadState(
    val phase: ApkDownloadPhase = ApkDownloadPhase.IDLE,
    val targetVersionName: String? = null,
    val assetName: String? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val progressFraction: Float = 0f,
    val sha256Expected: String? = null,
    val sha256Actual: String? = null,
    val sha256Verified: Boolean = false,
    val downloadedApkPath: String? = null,
    val downloadedVersionCode: Long? = null,
    val failure: ApkVerificationFailure? = null,
    val errorDetail: String? = null
)
