package kg.fs.veylo.rss.update.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.update.domain.ApkVerificationFailure
import kg.fs.veylo.rss.update.domain.InstalledAppVersion
import kg.fs.veylo.rss.update.domain.ObsoleteVersionPolicy
import kg.fs.veylo.rss.update.domain.UpdatePolicyEvaluator
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class VerifiedApkMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val sha256Hex: String,
    val signerSha256Set: Set<String>
)

sealed interface ApkVerificationOutcome {
    data class Valid(
        val actualSha256: String,
        val archiveVersionName: String,
        val archiveVersionCode: Long
    ) : ApkVerificationOutcome

    data class Invalid(
        val failure: ApkVerificationFailure,
        val detail: String? = null
    ) : ApkVerificationOutcome
}

class ApkVerifierAndInstaller(private val context: Context) {

    private val appContext = context.applicationContext

    fun getInstalledAppVersion(): InstalledAppVersion {
        val pm = appContext.packageManager
        val pkgName = appContext.packageName
        val info = runCatching { getPackageInfoCompat(pm, pkgName, 0) }.getOrNull()
        val realCode = info?.let { PackageInfoCompat.getLongVersionCode(it) }
            ?: BuildConfig.VERSION_CODE.toLong()
        val realName = info?.versionName?.takeIf { it.isNotBlank() }
            ?: BuildConfig.VERSION_NAME
        return InstalledAppVersion(
            packageName = pkgName,
            versionName = realName,
            versionCode = realCode
        )
    }

    fun getInstalledSigningCertSha256(): Set<String> {
        val pm = appContext.packageManager
        val pkgName = appContext.packageName
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = runCatching { getPackageInfoCompat(pm, pkgName, flags) }.getOrNull()
            ?: return emptySet()
        return extractSigningSha256(info)
    }

    fun verifyDownloadedApk(
        apkFile: File,
        expectedSha256: String?,
        policy: ObsoleteVersionPolicy?
    ): ApkVerificationOutcome {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkVerificationOutcome.Invalid(ApkVerificationFailure.CORRUPT_APK, "Missing APK file")
        }

        val actualSha256 = runCatching { computeFileSha256(apkFile) }.getOrNull()
            ?: return ApkVerificationOutcome.Invalid(ApkVerificationFailure.CORRUPT_APK, "Checksum read failed")

        val normalizedExpected = UpdatePolicyEvaluator.normalizeSha256String(expectedSha256)
        if (normalizedExpected != null && !normalizedExpected.equals(actualSha256, ignoreCase = true)) {
            return ApkVerificationOutcome.Invalid(
                ApkVerificationFailure.SHA256_MISMATCH,
                "Expected $normalizedExpected but got $actualSha256"
            )
        }

        val pm = appContext.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull() ?: return ApkVerificationOutcome.Invalid(
            ApkVerificationFailure.CORRUPT_APK,
            "Unable to parse APK archive"
        )

        val archiveMeta = VerifiedApkMetadata(
            packageName = archiveInfo.packageName.orEmpty(),
            versionName = archiveInfo.versionName.orEmpty(),
            versionCode = PackageInfoCompat.getLongVersionCode(archiveInfo),
            sha256Hex = actualSha256,
            signerSha256Set = extractSigningSha256(archiveInfo)
        )

        return verifyParsedMetadata(
            installed = getInstalledAppVersion(),
            installedSigners = getInstalledSigningCertSha256(),
            archive = archiveMeta,
            expectedSha256 = normalizedExpected,
            policy = policy
        )
    }

    fun canRequestPackageInstalls(): Boolean {
        return appContext.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownAppSourcesSettings(activityOrContext: Context): Boolean {
        val uri = Uri.fromParts("package", appContext.packageName, null)
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, uri).apply {
            if (activityOrContext !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activityOrContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchSystemInstaller(activityOrContext: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        val authority = "${appContext.packageName}.fileprovider"
        val contentUri = runCatching {
            FileProvider.getUriForFile(appContext, authority, apkFile)
        }.getOrNull() ?: return false

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (activityOrContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            activityOrContext.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    fun updatesDirectory(): File = File(appContext.cacheDir, "updates").apply { mkdirs() }

    companion object {
        fun verifyParsedMetadata(
            installed: InstalledAppVersion,
            installedSigners: Set<String>,
            archive: VerifiedApkMetadata,
            expectedSha256: String?,
            policy: ObsoleteVersionPolicy?
        ): ApkVerificationOutcome {
            val normalizedExpected = UpdatePolicyEvaluator.normalizeSha256String(expectedSha256)
            if (normalizedExpected != null && !normalizedExpected.equals(archive.sha256Hex, ignoreCase = true)) {
                return ApkVerificationOutcome.Invalid(
                    ApkVerificationFailure.SHA256_MISMATCH,
                    "Expected $normalizedExpected vs actual ${archive.sha256Hex}"
                )
            }

            if (archive.packageName != installed.packageName) {
                return ApkVerificationOutcome.Invalid(
                    ApkVerificationFailure.PACKAGE_NAME_MISMATCH,
                    "APK package ${archive.packageName} != ${installed.packageName}"
                )
            }

            if (archive.versionCode <= installed.versionCode) {
                return ApkVerificationOutcome.Invalid(
                    ApkVerificationFailure.VERSION_NOT_HIGHER,
                    "APK versionCode ${archive.versionCode} <= installed ${installed.versionCode}"
                )
            }

            if (installedSigners.isNotEmpty()) {
                if (archive.signerSha256Set.isEmpty() ||
                    archive.signerSha256Set.intersect(installedSigners).isEmpty()
                ) {
                    return ApkVerificationOutcome.Invalid(
                        ApkVerificationFailure.SIGNATURE_MISMATCH,
                        "Signing certificate does not match installed Veylo APK"
                    )
                }
            }

            if (policy != null) {
                val (blocked, reason) = UpdatePolicyEvaluator.isVersionBlocked(
                    versionName = archive.versionName,
                    versionCode = archive.versionCode,
                    policy = policy
                )
                if (blocked) {
                    return ApkVerificationOutcome.Invalid(
                        ApkVerificationFailure.DOWNLOADED_VERSION_BLOCKED,
                        reason ?: "Target APK version is blocked by policy"
                    )
                }
            }

            return ApkVerificationOutcome.Valid(
                actualSha256 = archive.sha256Hex,
                archiveVersionName = archive.versionName,
                archiveVersionCode = archive.versionCode
            )
        }

        fun computeFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        @Suppress("DEPRECATION")
        private fun getPackageInfoCompat(pm: PackageManager, pkg: String, flags: Int): PackageInfo? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkg, flags)
            }
        }

        @Suppress("DEPRECATION")
        private fun extractSigningSha256(info: PackageInfo): Set<String> {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = info.signingInfo
                when {
                    signingInfo == null -> null
                    signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                    else -> signingInfo.signingCertificateHistory
                }
            } else {
                info.signatures
            } ?: return emptySet()

            return signatures.mapNotNull { sig ->
                runCatching {
                    val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                    digest.joinToString("") { "%02x".format(it) }
                }.getOrNull()
            }.toSet()
        }
    }
}
