package kg.fs.veylo.rss.update.domain

import android.os.Build
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

sealed interface JsonParseOutcome<out T> {
    data class Valid<T>(val value: T) : JsonParseOutcome<T>
    data class Invalid(val reason: String) : JsonParseOutcome<Nothing>
}

object UpdatePolicyEvaluator {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val sha256HexRegex = Regex("(?i)\\b[a-f0-9]{64}\\b")

    fun parseLatestReleaseJson(rawJson: String): JsonParseOutcome<GitHubReleaseInfo> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return JsonParseOutcome.Invalid("Empty release JSON")

        val root = try {
            json.parseToJsonElement(trimmed).jsonObject
        } catch (t: Throwable) {
            return JsonParseOutcome.Invalid("Malformed release JSON: ${t.message}")
        }

        val isDraft = (root["draft"] as? JsonPrimitive)?.booleanOrNull ?: false
        val isPrerelease = (root["prerelease"] as? JsonPrimitive)?.booleanOrNull ?: false
        if (isDraft || isPrerelease) {
            return JsonParseOutcome.Invalid("Draft or prerelease ignored")
        }

        val tagName = (root["tag_name"] as? JsonPrimitive)?.content?.trim().orEmpty()
        if (tagName.isEmpty()) {
            return JsonParseOutcome.Invalid("Missing tag_name")
        }

        val versionName = SemanticVersion.normalizeTag(tagName)
        if (SemanticVersion.parse(versionName) == null) {
            return JsonParseOutcome.Invalid("Unrecognized release version format: $tagName")
        }

        val releaseName = (root["name"] as? JsonPrimitive)?.content?.trim()
            ?.takeIf { it.isNotEmpty() } ?: tagName
        val body = (root["body"] as? JsonPrimitive)?.content.orEmpty()
        val publishedAt = (root["published_at"] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val htmlUrl = (root["html_url"] as? JsonPrimitive)?.content?.trim()
            ?.takeIf { it.startsWith("https://") }
            ?: "https://github.com/iloveddev/veylo-releases/releases/tag/$tagName"

        val assetsArray = root["assets"] as? JsonArray ?: JsonArray(emptyList())
        val parsedAssets = assetsArray.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = (obj["name"] as? JsonPrimitive)?.content?.trim().orEmpty()
            val url = (obj["browser_download_url"] as? JsonPrimitive)?.content?.trim().orEmpty()
            if (name.isEmpty() || !url.startsWith("https://")) return@mapNotNull null
            val size = (obj["size"] as? JsonPrimitive)?.longOrNull?.coerceAtLeast(0L) ?: 0L
            val rawDigest = (obj["digest"] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedDigest = normalizeSha256String(rawDigest)
            val contentType = (obj["content_type"] as? JsonPrimitive)?.content?.trim()
            GitHubReleaseAsset(
                name = name,
                downloadUrl = url,
                sizeBytes = size,
                sha256Digest = normalizedDigest,
                contentType = contentType
            )
        }

        return JsonParseOutcome.Valid(
            GitHubReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                name = releaseName,
                body = body,
                publishedAt = publishedAt,
                htmlUrl = htmlUrl,
                isDraft = false,
                isPrerelease = false,
                assets = parsedAssets
            )
        )
    }

    /**
     * Strictly validates unversioned.json schema before any policy is applied.
     * Any incomplete or corrupt structure returns Invalid and MUST NEVER trigger accidental blocking.
     */
    fun parseUnversionedPolicyJson(rawJson: String): JsonParseOutcome<ObsoleteVersionPolicy> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return JsonParseOutcome.Invalid("Empty unversioned.json")

        val root = try {
            json.parseToJsonElement(trimmed) as? JsonObject
                ?: return JsonParseOutcome.Invalid("unversioned.json root is not an object")
        } catch (t: Throwable) {
            return JsonParseOutcome.Invalid("Malformed unversioned.json: ${t.message}")
        }

        val schemaElem = root["schema_version"] as? JsonPrimitive
            ?: return JsonParseOutcome.Invalid("Missing schema_version")
        val schemaVersion = schemaElem.intOrNull
            ?: return JsonParseOutcome.Invalid("Invalid schema_version")
        if (schemaVersion < 1) {
            return JsonParseOutcome.Invalid("Unsupported schema_version: $schemaVersion")
        }

        val minCodeElem = root["minimum_version_code"] as? JsonPrimitive
            ?: return JsonParseOutcome.Invalid("Missing minimum_version_code")
        if (minCodeElem.isString) {
            return JsonParseOutcome.Invalid("minimum_version_code must be a number")
        }
        val minimumVersionCode = minCodeElem.longOrNull
            ?: return JsonParseOutcome.Invalid("Invalid minimum_version_code")
        if (minimumVersionCode < 0L) {
            return JsonParseOutcome.Invalid("Negative minimum_version_code: $minimumVersionCode")
        }

        val disabledElem: JsonElement = root["disabled_versions"]
            ?: return JsonParseOutcome.Invalid("Missing disabled_versions")
        val disabledArray = disabledElem as? JsonArray
            ?: return JsonParseOutcome.Invalid("disabled_versions must be an array")

        val disabledEntries = mutableListOf<DisabledVersionEntry>()
        for (item in disabledArray) {
            val obj = item as? JsonObject
                ?: return JsonParseOutcome.Invalid("disabled_versions element is not an object")
            val versionStr = (obj["version"] as? JsonPrimitive)?.let { prim ->
                if (!prim.isString) return JsonParseOutcome.Invalid("version field must be string")
                prim.content.trim().takeIf { it.isNotEmpty() }
            }
            val codeVal = (obj["version_code"] as? JsonPrimitive)?.let { prim ->
                if (prim.isString) return JsonParseOutcome.Invalid("version_code must be numeric")
                prim.longOrNull ?: return JsonParseOutcome.Invalid("Invalid version_code in entry")
            }
            if (versionStr == null && codeVal == null) {
                return JsonParseOutcome.Invalid("disabled_versions entry missing both version and version_code")
            }
            val reason = (obj["reason"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()
                ?.takeIf { it.isNotEmpty() }
            disabledEntries += DisabledVersionEntry(
                version = versionStr,
                versionCode = codeVal,
                reason = reason
            )
        }

        return JsonParseOutcome.Valid(
            ObsoleteVersionPolicy(
                schemaVersion = schemaVersion,
                minimumVersionCode = minimumVersionCode,
                disabledVersions = disabledEntries
            )
        )
    }

    fun selectCompatibleApkAsset(
        assets: List<GitHubReleaseAsset>,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()
    ): GitHubReleaseAsset? {
        val apkAssets = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) ||
                it.contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
        }
        if (apkAssets.isEmpty()) return null
        if (apkAssets.size == 1) return apkAssets.first()

        // Prefer ABI-specific match if release splits by ABI, else universal or Veylo-v*.apk
        for (abi in supportedAbis) {
            val matched = apkAssets.firstOrNull {
                it.name.contains(abi, ignoreCase = true)
            }
            if (matched != null) return matched
        }
        return apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?: apkAssets.firstOrNull { it.name.startsWith("Veylo-v", ignoreCase = true) }
            ?: apkAssets.first()
    }

    fun findChecksumAsset(
        assets: List<GitHubReleaseAsset>,
        apkAsset: GitHubReleaseAsset?
    ): GitHubReleaseAsset? {
        if (apkAsset == null) return null
        val exact = assets.firstOrNull {
            it.name.equals("${apkAsset.name}.sha256", ignoreCase = true) ||
                it.name.equals("${apkAsset.name}.sha256sum", ignoreCase = true)
        }
        if (exact != null) return exact
        return assets.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true) ||
                it.name.endsWith(".sha256sum", ignoreCase = true) ||
                it.name.equals("SHA256SUMS", ignoreCase = true)
        }
    }

    fun extractExpectedSha256FromRelease(
        release: GitHubReleaseInfo,
        apkAsset: GitHubReleaseAsset?,
        checksumFileBody: String? = null
    ): String? {
        normalizeSha256String(apkAsset?.sha256Digest)?.let { return it }

        if (!checksumFileBody.isNullOrBlank()) {
            val targetName = apkAsset?.name.orEmpty()
            val lines = checksumFileBody.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            val matchingLine = lines.firstOrNull { line ->
                targetName.isNotEmpty() && line.contains(targetName, ignoreCase = true)
            } ?: lines.singleOrNull()
            if (matchingLine != null) {
                sha256HexRegex.find(matchingLine)?.value?.lowercase()?.let { return it }
            }
        }

        if (release.body.isNotBlank()) {
            val targetName = apkAsset?.name.orEmpty()
            for (line in release.body.lineSequence()) {
                val mentionsSha = line.contains("sha256", ignoreCase = true) ||
                    line.contains("sha-256", ignoreCase = true) ||
                    (targetName.isNotEmpty() && line.contains(targetName, ignoreCase = true))
                if (mentionsSha) {
                    sha256HexRegex.find(line)?.value?.lowercase()?.let { return it }
                }
            }
        }

        return null
    }

    fun normalizeSha256String(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val stripped = raw.trim().removePrefix("sha256:").removePrefix("SHA256:").trim()
        return sha256HexRegex.find(stripped)?.value?.lowercase()
    }

    fun isVersionBlocked(
        versionName: String?,
        versionCode: Long?,
        policy: ObsoleteVersionPolicy
    ): Pair<Boolean, String?> {
        if (versionCode != null && versionCode < policy.minimumVersionCode) {
            // Check if there is also an explicit disabled entry matching this version/code with a custom reason
            val specific = findMatchingDisabledEntry(versionName, versionCode, policy)
            return true to specific?.reason
        }
        val matched = findMatchingDisabledEntry(versionName, versionCode, policy)
        if (matched != null) {
            return true to matched.reason
        }
        return false to null
    }

    private fun findMatchingDisabledEntry(
        versionName: String?,
        versionCode: Long?,
        policy: ObsoleteVersionPolicy
    ): DisabledVersionEntry? {
        val parsedTarget = SemanticVersion.parse(versionName)
        return policy.disabledVersions.firstOrNull { entry ->
            val codeMatches = versionCode != null && entry.versionCode != null &&
                entry.versionCode == versionCode
            val versionMatches = if (versionName != null && entry.version != null) {
                val parsedEntry = SemanticVersion.parse(entry.version)
                if (parsedTarget != null && parsedEntry != null) {
                    parsedTarget == parsedEntry
                } else {
                    SemanticVersion.normalizeTag(entry.version)
                        .equals(SemanticVersion.normalizeTag(versionName), ignoreCase = true)
                }
            } else {
                false
            }
            codeMatches || versionMatches
        }
    }

    fun evaluate(
        installed: InstalledAppVersion,
        latestRelease: GitHubReleaseInfo?,
        policy: ObsoleteVersionPolicy?,
        checkedAtMillis: Long?,
        lastValidCheckAtMillis: Long?,
        isFromCache: Boolean,
        isOfflineError: Boolean,
        autoCheckOptionalUpdates: Boolean,
        dismissedOptionalTag: String?,
        errorDetail: String? = null,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()
    ): UpdateEvaluation {
        val apkAsset = latestRelease?.let { selectCompatibleApkAsset(it.assets, supportedAbis) }
        val checksumAsset = latestRelease?.let { findChecksumAsset(it.assets, apkAsset) }

        // 1. Evaluate obsolete / blocked policy FIRST (strictly overrides optional update state).
        // Network error with no valid cached policy MUST NEVER mark app obsolete.
        if (policy != null) {
            val belowMin = installed.versionCode < policy.minimumVersionCode
            val (blocked, reason) = isVersionBlocked(
                versionName = installed.versionName,
                versionCode = installed.versionCode,
                policy = policy
            )
            if (blocked) {
                val installedSemver = SemanticVersion.parse(installed.versionName)
                val publishedSemver = SemanticVersion.parse(latestRelease?.versionName)
                val releaseBlockedByVersion = if (latestRelease != null) {
                    isVersionBlocked(latestRelease.versionName, null, policy).first
                } else {
                    true
                }
                val releaseIsNewerOrEqual = if (installedSemver != null && publishedSemver != null) {
                    publishedSemver >= installedSemver
                } else {
                    latestRelease != null
                }
                val hasResolveApk = latestRelease != null &&
                    apkAsset != null &&
                    !releaseBlockedByVersion &&
                    releaseIsNewerOrEqual

                val noApkReason = when {
                    hasResolveApk -> null
                    latestRelease == null -> "no_release_published"
                    apkAsset == null -> "release_missing_apk"
                    releaseBlockedByVersion -> "latest_release_also_blocked"
                    !releaseIsNewerOrEqual -> "latest_not_newer"
                    else -> "no_compatible_apk"
                }

                return UpdateEvaluation(
                    status = UpdateStatus.OBSOLETE_BLOCKED,
                    supportStatus = SupportStatus.OBSOLETE,
                    installedVersion = installed,
                    latestRelease = latestRelease,
                    selectedApkAsset = apkAsset,
                    checksumAsset = checksumAsset,
                    blockReason = reason,
                    matchedByMinimumCode = belowMin,
                    hasCompatibleResolveApk = hasResolveApk,
                    noCompatibleApkReason = noApkReason,
                    checkedAtMillis = checkedAtMillis,
                    lastValidCheckAtMillis = lastValidCheckAtMillis,
                    isFromCache = isFromCache,
                    isOfflineError = isOfflineError,
                    shouldShowOptionalPrompt = false,
                    autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                    errorDetail = errorDetail
                )
            }
        }

        // 2. Network error without blocking policy: report OFFLINE safely, never block app usage.
        if (isOfflineError && latestRelease == null) {
            return UpdateEvaluation(
                status = UpdateStatus.OFFLINE,
                supportStatus = if (policy != null) SupportStatus.SUPPORTED else SupportStatus.UNKNOWN_OFFLINE,
                installedVersion = installed,
                latestRelease = null,
                selectedApkAsset = null,
                checksumAsset = null,
                checkedAtMillis = checkedAtMillis,
                lastValidCheckAtMillis = lastValidCheckAtMillis,
                isFromCache = isFromCache,
                isOfflineError = true,
                shouldShowOptionalPrompt = false,
                autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                errorDetail = errorDetail
            )
        }

        // 3. Compare installed version vs latest stable GitHub release numerically
        val installedSemver = SemanticVersion.parse(installed.versionName)
        val publishedSemver = SemanticVersion.parse(latestRelease?.versionName)

        if (latestRelease == null || installedSemver == null || publishedSemver == null) {
            val status = if (isOfflineError) UpdateStatus.OFFLINE else UpdateStatus.UP_TO_DATE
            return UpdateEvaluation(
                status = status,
                supportStatus = if (policy != null) SupportStatus.SUPPORTED else SupportStatus.UNKNOWN_OFFLINE,
                installedVersion = installed,
                latestRelease = latestRelease,
                selectedApkAsset = apkAsset,
                checksumAsset = checksumAsset,
                checkedAtMillis = checkedAtMillis,
                lastValidCheckAtMillis = lastValidCheckAtMillis,
                isFromCache = isFromCache,
                isOfflineError = isOfflineError,
                shouldShowOptionalPrompt = false,
                autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                errorDetail = errorDetail
            )
        }

        val cmp = publishedSemver.compareTo(installedSemver)
        return when {
            cmp > 0 -> {
                val hasApk = apkAsset != null
                val dismissed = dismissedOptionalTag != null &&
                    SemanticVersion.normalizeTag(dismissedOptionalTag)
                        .equals(SemanticVersion.normalizeTag(latestRelease.tagName), ignoreCase = true)
                val status = if (isOfflineError) UpdateStatus.OFFLINE else UpdateStatus.UPDATE_AVAILABLE
                UpdateEvaluation(
                    status = status,
                    supportStatus = SupportStatus.SUPPORTED,
                    installedVersion = installed,
                    latestRelease = latestRelease,
                    selectedApkAsset = apkAsset,
                    checksumAsset = checksumAsset,
                    hasCompatibleResolveApk = hasApk,
                    noCompatibleApkReason = if (!hasApk) "release_missing_apk" else null,
                    checkedAtMillis = checkedAtMillis,
                    lastValidCheckAtMillis = lastValidCheckAtMillis,
                    isFromCache = isFromCache,
                    isOfflineError = isOfflineError,
                    shouldShowOptionalPrompt = autoCheckOptionalUpdates && !dismissed && hasApk && !isOfflineError,
                    autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                    errorDetail = errorDetail
                )
            }
            cmp < 0 -> {
                val status = if (isOfflineError) UpdateStatus.OFFLINE else UpdateStatus.DEV_AHEAD
                UpdateEvaluation(
                    status = status,
                    supportStatus = SupportStatus.SUPPORTED,
                    installedVersion = installed,
                    latestRelease = latestRelease,
                    selectedApkAsset = apkAsset,
                    checksumAsset = checksumAsset,
                    checkedAtMillis = checkedAtMillis,
                    lastValidCheckAtMillis = lastValidCheckAtMillis,
                    isFromCache = isFromCache,
                    isOfflineError = isOfflineError,
                    shouldShowOptionalPrompt = false,
                    autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                    errorDetail = errorDetail
                )
            }
            else -> {
                val status = if (isOfflineError) UpdateStatus.OFFLINE else UpdateStatus.UP_TO_DATE
                UpdateEvaluation(
                    status = status,
                    supportStatus = SupportStatus.SUPPORTED,
                    installedVersion = installed,
                    latestRelease = latestRelease,
                    selectedApkAsset = apkAsset,
                    checksumAsset = checksumAsset,
                    checkedAtMillis = checkedAtMillis,
                    lastValidCheckAtMillis = lastValidCheckAtMillis,
                    isFromCache = isFromCache,
                    isOfflineError = isOfflineError,
                    shouldShowOptionalPrompt = false,
                    autoCheckOptionalUpdates = autoCheckOptionalUpdates,
                    errorDetail = errorDetail
                )
            }
        }
    }
}
