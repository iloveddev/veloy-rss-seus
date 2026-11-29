package kg.fs.veylo.rss.update.data

import android.content.Context
import kg.fs.veylo.rss.update.domain.ApkDownloadPhase
import kg.fs.veylo.rss.update.domain.ApkDownloadState
import kg.fs.veylo.rss.update.domain.ApkVerificationFailure
import kg.fs.veylo.rss.update.domain.GitHubReleaseInfo
import kg.fs.veylo.rss.update.domain.JsonParseOutcome
import kg.fs.veylo.rss.update.domain.ObsoleteVersionPolicy
import kg.fs.veylo.rss.update.domain.SupportStatus
import kg.fs.veylo.rss.update.domain.UpdateEvaluation
import kg.fs.veylo.rss.update.domain.UpdatePolicyEvaluator
import kg.fs.veylo.rss.update.domain.UpdateStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import java.io.File

class UpdateRepository(
    private val client: GitHubUpdateClient,
    private val cacheStore: UpdateCacheStore,
    private val verifierAndInstaller: ApkVerifierAndInstaller,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private val checkMutex = Mutex()

    private val _evaluation = MutableStateFlow(buildInitialEvaluation())
    val evaluation: StateFlow<UpdateEvaluation> = _evaluation.asStateFlow()

    private val _downloadState = MutableStateFlow(ApkDownloadState())
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var activeDownloadCall: Call? = null
    private var activeDownloadJob: Job? = null
    private var activeDownloadTempTarget: File? = null

    private fun buildInitialEvaluation(): UpdateEvaluation {
        val installed = verifierAndInstaller.getInstalledAppVersion()
        val cachedRelease = cacheStore.getCachedReleaseJson()
            ?.let { (UpdatePolicyEvaluator.parseLatestReleaseJson(it) as? JsonParseOutcome.Valid)?.value }
        val cachedPolicy = cacheStore.getCachedPolicyJson()
            ?.let { (UpdatePolicyEvaluator.parseUnversionedPolicyJson(it) as? JsonParseOutcome.Valid)?.value }
        return UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = cachedRelease,
            policy = cachedPolicy,
            checkedAtMillis = cacheStore.getLastCheckedAtMillis(),
            lastValidCheckAtMillis = cacheStore.getLastValidCheckAtMillis(),
            isFromCache = cachedRelease != null || cachedPolicy != null,
            isOfflineError = false,
            autoCheckOptionalUpdates = cacheStore.isAutoCheckOptionalUpdatesEnabled(),
            dismissedOptionalTag = cacheStore.getDismissedOptionalTag()
        )
    }

    /**
     * Checks GitHub Releases + unversioned.json asynchronously while deduplicating concurrent calls
     * and respecting the 15-minute cache TTL unless [force] is true.
     * Note: [autoCheckOptionalUpdatesEnabled == false] NEVER disables checking unversioned.json.
     */
    suspend fun checkForUpdates(force: Boolean = false): UpdateEvaluation = checkMutex.withLock {
        val now = clockMillis()
        val autoOptionalEnabled = cacheStore.isAutoCheckOptionalUpdatesEnabled()

        if (!force && cacheStore.isCacheValid(now)) {
            val cachedEval = evaluateFromCache(
                now = now,
                isFromCache = true,
                isOfflineError = false,
                autoOptionalEnabled = autoOptionalEnabled,
                errorDetail = null
            )
            _evaluation.value = cachedEval
            return@withLock cachedEval
        }

        _evaluation.value = _evaluation.value.copy(isChecking = true, errorDetail = null)

        val shouldFetchReleaseNow = force || autoOptionalEnabled

        val policyOutcome: RemoteFetchOutcome
        var releaseOutcome: RemoteFetchOutcome?

        if (shouldFetchReleaseNow) {
            val pair = coroutineScope {
                val pDef = async(Dispatchers.IO) {
                    client.fetchUnversionedPolicyRaw(ifNoneMatchEtag = cacheStore.getCachedPolicyEtag())
                }
                val rDef = async(Dispatchers.IO) {
                    client.fetchLatestReleaseRaw(ifNoneMatchEtag = cacheStore.getCachedReleaseEtag())
                }
                pDef.await() to rDef.await()
            }
            policyOutcome = pair.first
            releaseOutcome = pair.second
        } else {
            policyOutcome = client.fetchUnversionedPolicyRaw(ifNoneMatchEtag = cacheStore.getCachedPolicyEtag())
            releaseOutcome = null
        }

        var hadNetworkFailure = false
        var hadAnySuccess = false
        var lastErrorMsg: String? = null

        val resolvedPolicy: ObsoleteVersionPolicy? = when (policyOutcome) {
            is RemoteFetchOutcome.Ok -> {
                when (val parsed = UpdatePolicyEvaluator.parseUnversionedPolicyJson(policyOutcome.body)) {
                    is JsonParseOutcome.Valid -> {
                        cacheStore.savePolicyCache(policyOutcome.body, policyOutcome.etag)
                        hadAnySuccess = true
                        parsed.value
                    }
                    is JsonParseOutcome.Invalid -> {
                        // Invalid or incomplete JSON MUST NEVER cause accidental blocking.
                        // Keep last valid cached policy if valid, otherwise fail open.
                        lastErrorMsg = parsed.reason
                        loadValidCachedPolicy()
                    }
                }
            }
            is RemoteFetchOutcome.NotModified -> {
                hadAnySuccess = true
                loadValidCachedPolicy()
            }
            is RemoteFetchOutcome.NotFound -> {
                hadAnySuccess = true
                loadValidCachedPolicy()
            }
            is RemoteFetchOutcome.RateLimited -> {
                hadNetworkFailure = true
                lastErrorMsg = policyOutcome.detail
                loadValidCachedPolicy()
            }
            is RemoteFetchOutcome.Failure -> {
                hadNetworkFailure = true
                lastErrorMsg = policyOutcome.detail
                loadValidCachedPolicy()
            }
        }

        val installedNow = verifierAndInstaller.getInstalledAppVersion()
        val isBlockedByPolicy = resolvedPolicy != null && UpdatePolicyEvaluator.isVersionBlocked(
            versionName = installedNow.versionName,
            versionCode = installedNow.versionCode,
            policy = resolvedPolicy
        ).first

        // Even if optional update checks are toggled off, if the app is obsolete we must fetch
        // the latest release so the user can upgrade out of the block if a compatible APK exists.
        if (releaseOutcome == null && isBlockedByPolicy) {
            releaseOutcome = client.fetchLatestReleaseRaw(ifNoneMatchEtag = cacheStore.getCachedReleaseEtag())
        }

        val resolvedRelease: GitHubReleaseInfo? = when (releaseOutcome) {
            null -> loadValidCachedRelease()
            is RemoteFetchOutcome.Ok -> {
                when (val parsed = UpdatePolicyEvaluator.parseLatestReleaseJson(releaseOutcome.body)) {
                    is JsonParseOutcome.Valid -> {
                        cacheStore.saveReleaseCache(releaseOutcome.body, releaseOutcome.etag)
                        hadAnySuccess = true
                        parsed.value
                    }
                    is JsonParseOutcome.Invalid -> {
                        lastErrorMsg = lastErrorMsg ?: parsed.reason
                        loadValidCachedRelease()
                    }
                }
            }
            is RemoteFetchOutcome.NotModified -> {
                hadAnySuccess = true
                loadValidCachedRelease()
            }
            is RemoteFetchOutcome.NotFound -> {
                // Repo currently has zero stable releases
                hadAnySuccess = true
                null
            }
            is RemoteFetchOutcome.RateLimited -> {
                hadNetworkFailure = true
                lastErrorMsg = lastErrorMsg ?: releaseOutcome.detail
                loadValidCachedRelease()
            }
            is RemoteFetchOutcome.Failure -> {
                hadNetworkFailure = true
                lastErrorMsg = lastErrorMsg ?: releaseOutcome.detail
                loadValidCachedRelease()
            }
        }

        cacheStore.recordCheckTimestamps(
            checkedAtMillis = now,
            succeeded = !hadNetworkFailure || hadAnySuccess
        )

        val evaluated = UpdatePolicyEvaluator.evaluate(
            installed = installedNow,
            latestRelease = resolvedRelease,
            policy = resolvedPolicy,
            checkedAtMillis = now,
            lastValidCheckAtMillis = cacheStore.getLastValidCheckAtMillis(),
            isFromCache = hadNetworkFailure && (resolvedRelease != null || resolvedPolicy != null),
            isOfflineError = hadNetworkFailure,
            autoCheckOptionalUpdates = autoOptionalEnabled,
            dismissedOptionalTag = cacheStore.getDismissedOptionalTag(),
            errorDetail = if (hadNetworkFailure) lastErrorMsg else null
        )
        _evaluation.value = evaluated
        evaluated
    }

    fun dismissOptionalUpdateForLater(tagName: String) {
        cacheStore.dismissOptionalTag(tagName)
        _evaluation.value = _evaluation.value.copy(shouldShowOptionalPrompt = false)
    }

    fun setAutoCheckOptionalUpdates(enabled: Boolean) {
        cacheStore.setAutoCheckOptionalUpdatesEnabled(enabled)
        if (enabled) {
            cacheStore.clearDismissedOptionalTag()
        }
        val current = _evaluation.value
        val showPrompt = enabled &&
            current.status == UpdateStatus.UPDATE_AVAILABLE &&
            current.hasCompatibleResolveApk &&
            !current.isOfflineError
        _evaluation.value = current.copy(
            autoCheckOptionalUpdates = enabled,
            shouldShowOptionalPrompt = showPrompt
        )
    }

    fun startApkDownloadAndVerification(
        scope: CoroutineScope,
        activityContext: Context,
        releaseOverride: GitHubReleaseInfo? = null
    ) {
        if (activeDownloadJob?.isActive == true) return
        val currentEval = _evaluation.value
        val release = releaseOverride ?: currentEval.latestRelease
        val asset = release?.let { UpdatePolicyEvaluator.selectCompatibleApkAsset(it.assets) }
        if (release == null || asset == null) {
            _downloadState.value = ApkDownloadState(
                phase = ApkDownloadPhase.FAILED,
                targetVersionName = release?.versionName,
                failure = ApkVerificationFailure.NO_COMPATIBLE_APK,
                errorDetail = "No compatible APK asset available in release"
            )
            return
        }

        val updatesDir = verifierAndInstaller.updatesDirectory()
        val safeName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)
        activeDownloadTempTarget = targetFile

        activeDownloadJob = scope.launch {
            _downloadState.value = ApkDownloadState(
                phase = ApkDownloadPhase.DOWNLOADING,
                targetVersionName = release.versionName,
                assetName = asset.name,
                bytesDownloaded = 0L,
                totalBytes = asset.sizeBytes.takeIf { it > 0L } ?: -1L,
                progressFraction = 0f
            )

            // Resolve expected SHA-256 (asset.digest, sidecar .sha256 file, or release body)
            val checksumAsset = UpdatePolicyEvaluator.findChecksumAsset(release.assets, asset)
            val checksumBody = if (asset.sha256Digest == null && checksumAsset != null) {
                client.fetchSmallTextAsset(checksumAsset.downloadUrl)
            } else {
                null
            }
            val expectedSha256 = UpdatePolicyEvaluator.extractExpectedSha256FromRelease(
                release = release,
                apkAsset = asset,
                checksumFileBody = checksumBody
            )

            val downloadResult = try {
                client.downloadApkToFile(
                    downloadUrl = asset.downloadUrl,
                    targetFile = targetFile,
                    expectedSizeHint = asset.sizeBytes,
                    onProgress = { downloaded, total ->
                        val frac = if (total > 0L) {
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        _downloadState.value = _downloadState.value.copy(
                            phase = ApkDownloadPhase.DOWNLOADING,
                            bytesDownloaded = downloaded,
                            totalBytes = total,
                            progressFraction = frac
                        )
                    },
                    onActiveCall = { call -> activeDownloadCall = call }
                )
            } catch (ce: CancellationException) {
                targetFile.delete()
                _downloadState.value = ApkDownloadState(
                    phase = ApkDownloadPhase.CANCELLED,
                    targetVersionName = release.versionName,
                    assetName = asset.name
                )
                throw ce
            }

            if (downloadResult.isFailure) {
                targetFile.delete()
                val err = downloadResult.exceptionOrNull()?.message
                _downloadState.value = ApkDownloadState(
                    phase = ApkDownloadPhase.FAILED,
                    targetVersionName = release.versionName,
                    assetName = asset.name,
                    failure = ApkVerificationFailure.NETWORK_ERROR,
                    errorDetail = err
                )
                return@launch
            }

            _downloadState.value = _downloadState.value.copy(
                phase = ApkDownloadPhase.VERIFYING_CHECKSUM,
                progressFraction = 1f,
                sha256Expected = expectedSha256
            )

            val policy = loadValidCachedPolicy()
            _downloadState.value = _downloadState.value.copy(
                phase = ApkDownloadPhase.VERIFYING_PACKAGE
            )

            when (val verification = verifierAndInstaller.verifyDownloadedApk(targetFile, expectedSha256, policy)) {
                is ApkVerificationOutcome.Invalid -> {
                    targetFile.delete()
                    _downloadState.value = _downloadState.value.copy(
                        phase = ApkDownloadPhase.FAILED,
                        failure = verification.failure,
                        errorDetail = verification.detail
                    )
                }
                is ApkVerificationOutcome.Valid -> {
                    if (!verifierAndInstaller.canRequestPackageInstalls()) {
                        _downloadState.value = _downloadState.value.copy(
                            phase = ApkDownloadPhase.PERMISSION_REQUIRED,
                            sha256Actual = verification.actualSha256,
                            sha256Verified = expectedSha256 != null,
                            downloadedApkPath = targetFile.absolutePath,
                            downloadedVersionCode = verification.archiveVersionCode
                        )
                    } else {
                        val launched = verifierAndInstaller.launchSystemInstaller(activityContext, targetFile)
                        if (launched) {
                            _downloadState.value = _downloadState.value.copy(
                                phase = ApkDownloadPhase.INSTALLER_LAUNCHED,
                                sha256Actual = verification.actualSha256,
                                sha256Verified = expectedSha256 != null,
                                downloadedApkPath = targetFile.absolutePath,
                                downloadedVersionCode = verification.archiveVersionCode
                            )
                        } else {
                            _downloadState.value = _downloadState.value.copy(
                                phase = ApkDownloadPhase.FAILED,
                                downloadedApkPath = targetFile.absolutePath,
                                failure = ApkVerificationFailure.INSTALLER_LAUNCH_FAILED,
                                errorDetail = "Unable to open Android package installer"
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelActiveDownload() {
        activeDownloadCall?.cancel()
        activeDownloadCall = null
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        activeDownloadTempTarget?.delete()
        val prev = _downloadState.value
        if (prev.phase == ApkDownloadPhase.DOWNLOADING ||
            prev.phase == ApkDownloadPhase.VERIFYING_CHECKSUM ||
            prev.phase == ApkDownloadPhase.VERIFYING_PACKAGE
        ) {
            _downloadState.value = prev.copy(phase = ApkDownloadPhase.CANCELLED)
        }
    }

    fun requestInstallUnknownAppsPermission(activityContext: Context) {
        verifierAndInstaller.openUnknownAppSourcesSettings(activityContext)
    }

    fun retryInstallDownloadedApkIfPermitted(activityContext: Context) {
        val state = _downloadState.value
        val path = state.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            _downloadState.value = ApkDownloadState(phase = ApkDownloadPhase.IDLE)
            return
        }
        if (state.phase == ApkDownloadPhase.PERMISSION_REQUIRED &&
            verifierAndInstaller.canRequestPackageInstalls()
        ) {
            val launched = verifierAndInstaller.launchSystemInstaller(activityContext, file)
            _downloadState.value = if (launched) {
                state.copy(phase = ApkDownloadPhase.INSTALLER_LAUNCHED)
            } else {
                state.copy(
                    phase = ApkDownloadPhase.FAILED,
                    failure = ApkVerificationFailure.INSTALLER_LAUNCH_FAILED
                )
            }
        }
    }

    fun resetDownloadState() {
        if (activeDownloadJob?.isActive == true) {
            cancelActiveDownload()
        }
        _downloadState.value = ApkDownloadState()
    }

    private fun evaluateFromCache(
        now: Long,
        isFromCache: Boolean,
        isOfflineError: Boolean,
        autoOptionalEnabled: Boolean,
        errorDetail: String?
    ): UpdateEvaluation {
        return UpdatePolicyEvaluator.evaluate(
            installed = verifierAndInstaller.getInstalledAppVersion(),
            latestRelease = loadValidCachedRelease(),
            policy = loadValidCachedPolicy(),
            checkedAtMillis = cacheStore.getLastCheckedAtMillis() ?: now,
            lastValidCheckAtMillis = cacheStore.getLastValidCheckAtMillis(),
            isFromCache = isFromCache,
            isOfflineError = isOfflineError,
            autoCheckOptionalUpdates = autoOptionalEnabled,
            dismissedOptionalTag = cacheStore.getDismissedOptionalTag(),
            errorDetail = errorDetail
        )
    }

    private fun loadValidCachedRelease(): GitHubReleaseInfo? {
        val raw = cacheStore.getCachedReleaseJson() ?: return null
        return (UpdatePolicyEvaluator.parseLatestReleaseJson(raw) as? JsonParseOutcome.Valid)?.value
    }

    private fun loadValidCachedPolicy(): ObsoleteVersionPolicy? {
        val raw = cacheStore.getCachedPolicyJson() ?: return null
        return (UpdatePolicyEvaluator.parseUnversionedPolicyJson(raw) as? JsonParseOutcome.Valid)?.value
    }
}
