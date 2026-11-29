package kg.fs.veylo.rss.update

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.data.local.database.RssIdeDatabase
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.SubscriptionEntity
import kg.fs.veylo.rss.domain.FeedStatus
import kg.fs.veylo.rss.update.data.ApkVerificationOutcome
import kg.fs.veylo.rss.update.data.ApkVerifierAndInstaller
import kg.fs.veylo.rss.update.data.GitHubUpdateClient
import kg.fs.veylo.rss.update.data.LocalDataExporter
import kg.fs.veylo.rss.update.data.UpdateCacheStore
import kg.fs.veylo.rss.update.data.UpdateRepository
import kg.fs.veylo.rss.update.data.VerifiedApkMetadata
import kg.fs.veylo.rss.update.domain.ApkDownloadPhase
import kg.fs.veylo.rss.update.domain.ApkVerificationFailure
import kg.fs.veylo.rss.update.domain.InstalledAppVersion
import kg.fs.veylo.rss.update.domain.JsonParseOutcome
import kg.fs.veylo.rss.update.domain.ObsoleteVersionPolicy
import kg.fs.veylo.rss.update.domain.SemanticVersion
import kg.fs.veylo.rss.update.domain.SupportStatus
import kg.fs.veylo.rss.update.domain.UpdatePolicyEvaluator
import kg.fs.veylo.rss.update.domain.UpdateStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class UpdateSystemTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("test_update_cache", Context.MODE_PRIVATE).edit().clear().commit()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `real gradle versionName and versionCode incremented from 1_1_0 (2) to 1_1_1 (3)`() {
        assertEquals("kg.fs.veylo.rss", BuildConfig.APPLICATION_ID)
        assertEquals("1.1.1", BuildConfig.VERSION_NAME)
        assertEquals(3, BuildConfig.VERSION_CODE)
    }

    @Test
    fun `semantic version comparator handles numeric segments 1_1_10 gt 1_1_9 and v prefixes`() {
        val v119 = SemanticVersion.parse("1.1.9")!!
        val v1110 = SemanticVersion.parse("1.1.10")!!
        val vPrefixed = SemanticVersion.parse("v1.1.10")!!
        val v120 = SemanticVersion.parse("V1.2.0")!!

        assertTrue(v1110 > v119)
        assertEquals(v1110, vPrefixed)
        assertTrue(v120 > v1110)
    }

    @Test
    fun `invalid unversioned json never triggers accidental blocking`() {
        val malformed = """{ invalid json"""
        val missingFields = """{"schema_version":1}"""
        val negativeMin = """{"schema_version":1,"minimum_version_code":-1,"disabled_versions":[]}"""
        val stringMin = """{"schema_version":1,"minimum_version_code":"5","disabled_versions":[]}"""
        val badEntry = """{"schema_version":1,"minimum_version_code":1,"disabled_versions":[{}]}"""

        assertTrue(UpdatePolicyEvaluator.parseUnversionedPolicyJson(malformed) is JsonParseOutcome.Invalid)
        assertTrue(UpdatePolicyEvaluator.parseUnversionedPolicyJson(missingFields) is JsonParseOutcome.Invalid)
        assertTrue(UpdatePolicyEvaluator.parseUnversionedPolicyJson(negativeMin) is JsonParseOutcome.Invalid)
        assertTrue(UpdatePolicyEvaluator.parseUnversionedPolicyJson(stringMin) is JsonParseOutcome.Invalid)
        assertTrue(UpdatePolicyEvaluator.parseUnversionedPolicyJson(badEntry) is JsonParseOutcome.Invalid)
    }

    @Test
    fun `draft and prerelease github responses are ignored`() {
        val draftJson = """{"tag_name":"v1.2.0","draft":true,"prerelease":false,"assets":[]}"""
        val preJson = """{"tag_name":"v1.2.0","draft":false,"prerelease":true,"assets":[]}"""
        assertTrue(UpdatePolicyEvaluator.parseLatestReleaseJson(draftJson) is JsonParseOutcome.Invalid)
        assertTrue(UpdatePolicyEvaluator.parseLatestReleaseJson(preJson) is JsonParseOutcome.Invalid)
    }

    @Test
    fun `evaluator handles up to date, optional update, dev ahead, and obsolete priority`() {
        val installed = InstalledAppVersion("kg.fs.veylo.rss", "1.1.1", 3L)
        val allowPolicy = ObsoleteVersionPolicy(1, 1L, emptyList())

        val sameRelease = (UpdatePolicyEvaluator.parseLatestReleaseJson(
            releaseJson(tag = "v1.1.1", apkName = "Veylo-v1.1.1.apk")
        ) as JsonParseOutcome.Valid).value

        // 1. Up to date
        val upToDate = UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = sameRelease,
            policy = allowPolicy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.UP_TO_DATE, upToDate.status)
        assertFalse(upToDate.shouldShowOptionalPrompt)

        // 2. Optional update available (1.1.1 -> 1.1.2)
        val newerRelease = (UpdatePolicyEvaluator.parseLatestReleaseJson(
            releaseJson(tag = "v1.1.2", apkName = "Veylo-v1.1.2.apk")
        ) as JsonParseOutcome.Valid).value
        val optional = UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = newerRelease,
            policy = allowPolicy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.UPDATE_AVAILABLE, optional.status)
        assertTrue(optional.shouldShowOptionalPrompt)
        assertTrue(optional.hasCompatibleResolveApk)

        // 3. Installed > published (dev build 1.2.0 vs published 1.1.2)
        val devEval = UpdatePolicyEvaluator.evaluate(
            installed = InstalledAppVersion("kg.fs.veylo.rss", "1.2.0", 10L),
            latestRelease = newerRelease,
            policy = allowPolicy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.DEV_AHEAD, devEval.status)
        assertFalse(devEval.shouldShowOptionalPrompt)

        // 4. Explicit disabled_versions block overrides optional update
        val explicitBlockPolicy = (UpdatePolicyEvaluator.parseUnversionedPolicyJson(
            """
            {
              "schema_version": 1,
              "minimum_version_code": 1,
              "disabled_versions": [
                {"version": "1.1.1", "version_code": 3, "reason": "Esta versión ya no recibe soporte."}
              ]
            }
            """.trimIndent()
        ) as JsonParseOutcome.Valid).value
        val blockedEval = UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = newerRelease,
            policy = explicitBlockPolicy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.OBSOLETE_BLOCKED, blockedEval.status)
        assertEquals(SupportStatus.OBSOLETE, blockedEval.supportStatus)
        assertEquals("Esta versión ya no recibe soporte.", blockedEval.blockReason)
        assertTrue(blockedEval.hasCompatibleResolveApk)
        assertFalse(blockedEval.shouldShowOptionalPrompt)

        // 5. Below minimum_version_code
        val minCodePolicy = ObsoleteVersionPolicy(1, 5L, emptyList())
        val belowMinEval = UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = newerRelease,
            policy = minCodePolicy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.OBSOLETE_BLOCKED, belowMinEval.status)
        assertTrue(belowMinEval.matchedByMinimumCode)
    }

    @Test
    fun `obsolete version with release missing APK reports no compatible resolve APK`() {
        val installed = InstalledAppVersion("kg.fs.veylo.rss", "1.1.1", 3L)
        val policy = ObsoleteVersionPolicy(1, 5L, emptyList())
        val releaseNoApk = (UpdatePolicyEvaluator.parseLatestReleaseJson(
            releaseJson(tag = "v1.1.2", apkName = null)
        ) as JsonParseOutcome.Valid).value

        val eval = UpdatePolicyEvaluator.evaluate(
            installed = installed,
            latestRelease = releaseNoApk,
            policy = policy,
            checkedAtMillis = 1000L,
            lastValidCheckAtMillis = 1000L,
            isFromCache = false,
            isOfflineError = false,
            autoCheckOptionalUpdates = true,
            dismissedOptionalTag = null
        )
        assertEquals(UpdateStatus.OBSOLETE_BLOCKED, eval.status)
        assertFalse(eval.hasCompatibleResolveApk)
        assertEquals("release_missing_apk", eval.noCompatibleApkReason)
    }

    @Test
    fun `apk metadata verification rejects bad sha256, package, downgrade, cert mismatch, blocked version`() {
        val installed = InstalledAppVersion("kg.fs.veylo.rss", "1.1.1", 3L)
        val goodCert = "a".repeat(64)
        val badCert = "b".repeat(64)
        val goodSha = "c".repeat(64)
        val otherSha = "d".repeat(64)
        val allowPolicy = ObsoleteVersionPolicy(1, 1L, emptyList())

        val validArchive = VerifiedApkMetadata(
            packageName = "kg.fs.veylo.rss",
            versionName = "1.1.2",
            versionCode = 4L,
            sha256Hex = goodSha,
            signerSha256Set = setOf(goodCert)
        )

        assertTrue(
            ApkVerifierAndInstaller.verifyParsedMetadata(
                installed, setOf(goodCert), validArchive, goodSha, allowPolicy
            ) is ApkVerificationOutcome.Valid
        )

        val badShaOutcome = ApkVerifierAndInstaller.verifyParsedMetadata(
            installed, setOf(goodCert), validArchive, otherSha, allowPolicy
        ) as ApkVerificationOutcome.Invalid
        assertEquals(ApkVerificationFailure.SHA256_MISMATCH, badShaOutcome.failure)

        val badPkgOutcome = ApkVerifierAndInstaller.verifyParsedMetadata(
            installed, setOf(goodCert), validArchive.copy(packageName = "com.evil.clone"), goodSha, allowPolicy
        ) as ApkVerificationOutcome.Invalid
        assertEquals(ApkVerificationFailure.PACKAGE_NAME_MISMATCH, badPkgOutcome.failure)

        val downgradeOutcome = ApkVerifierAndInstaller.verifyParsedMetadata(
            installed, setOf(goodCert), validArchive.copy(versionCode = 3L), goodSha, allowPolicy
        ) as ApkVerificationOutcome.Invalid
        assertEquals(ApkVerificationFailure.VERSION_NOT_HIGHER, downgradeOutcome.failure)

        val certMismatchOutcome = ApkVerifierAndInstaller.verifyParsedMetadata(
            installed, setOf(goodCert), validArchive.copy(signerSha256Set = setOf(badCert)), goodSha, allowPolicy
        ) as ApkVerificationOutcome.Invalid
        assertEquals(ApkVerificationFailure.SIGNATURE_MISMATCH, certMismatchOutcome.failure)

        val blockedPolicy = ObsoleteVersionPolicy(1, 10L, emptyList())
        val blockedTargetOutcome = ApkVerifierAndInstaller.verifyParsedMetadata(
            installed, setOf(goodCert), validArchive, goodSha, blockedPolicy
        ) as ApkVerificationOutcome.Invalid
        assertEquals(ApkVerificationFailure.DOWNLOADED_VERSION_BLOCKED, blockedTargetOutcome.failure)
    }

    @Test
    fun `repository caches 15 min, supports ETag 304, fails open offline, enforces unversioned even when optional off`() = runBlocking {
        var fakeClock = 1_000_000L
        val prefs = context.getSharedPreferences("test_update_cache", Context.MODE_PRIVATE)
        val cacheStore = UpdateCacheStore(context, prefsOverride = prefs)
        val client = GitHubUpdateClient(
            client = OkHttpClient(),
            latestReleaseUrl = server.url("/releases/latest").toString(),
            unversionedPolicyUrl = server.url("/unversioned.json").toString(),
            enforceGitHubHostForDownloads = false
        )
        val repo = UpdateRepository(
            client = client,
            cacheStore = cacheStore,
            verifierAndInstaller = ApkVerifierAndInstaller(context),
            clockMillis = { fakeClock }
        )

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"rel-v112\"")
                .setBody(releaseJson("v1.1.2", "Veylo-v1.1.2.apk"))
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"pol-1\"")
                .setBody("""{"schema_version":1,"minimum_version_code":1,"disabled_versions":[]}""")
        )

        val firstEval = repo.checkForUpdates(force = false)
        assertEquals(UpdateStatus.UPDATE_AVAILABLE, firstEval.status)
        assertEquals(2, server.requestCount)

        // Within 15-minute cache -> 0 new HTTP requests
        fakeClock += 5 * 60 * 1000L
        repo.checkForUpdates(force = false)
        assertEquals(2, server.requestCount)

        // After 15 minutes -> sends If-None-Match ETags & handles 304
        fakeClock += 11 * 60 * 1000L
        server.enqueue(MockResponse().setResponseCode(304))
        server.enqueue(MockResponse().setResponseCode(304))
        val afterTtl = repo.checkForUpdates(force = false)
        assertEquals(UpdateStatus.UPDATE_AVAILABLE, afterTtl.status)
        assertEquals(4, server.requestCount)

        // Network failure must NEVER accidentally block
        fakeClock += 20 * 60 * 1000L
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(500))
        val offlineEval = repo.checkForUpdates(force = true)
        assertEquals(UpdateStatus.OFFLINE, offlineEval.status)
        assertTrue(offlineEval.isOfflineError)

        // Disabling automatic optional update checks MUST NOT disable obsolete version enforcement
        repo.setAutoCheckOptionalUpdates(false)
        fakeClock += 20 * 60 * 1000L
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"schema_version":1,"minimum_version_code":99,"disabled_versions":[]}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(releaseJson("v1.2.0", "Veylo-v1.2.0.apk"))
        )
        val enforcedBlocked = repo.checkForUpdates(force = false)
        assertEquals(UpdateStatus.OBSOLETE_BLOCKED, enforcedBlocked.status)
    }

    @Test
    fun `cancelling APK download cleans up partial file and sets CANCELLED state`() = runBlocking {
        val hugeSlowBody = Buffer().write(ByteArray(512 * 1024) { 1 })
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(hugeSlowBody)
                .throttleBody(4096, 100, java.util.concurrent.TimeUnit.MILLISECONDS)
        )

        val prefs = context.getSharedPreferences("test_update_cache", Context.MODE_PRIVATE)
        val cacheStore = UpdateCacheStore(context, prefsOverride = prefs)
        val client = GitHubUpdateClient(
            client = OkHttpClient(),
            latestReleaseUrl = server.url("/releases/latest").toString(),
            unversionedPolicyUrl = server.url("/unversioned.json").toString(),
            enforceGitHubHostForDownloads = false
        )
        val verifier = ApkVerifierAndInstaller(context)
        val repo = UpdateRepository(client, cacheStore, verifier)
        val release = (UpdatePolicyEvaluator.parseLatestReleaseJson(
            releaseJson("v1.1.2", "Veylo-v1.1.2.apk", downloadUrl = server.url("/Veylo-v1.1.2.apk").toString())
        ) as JsonParseOutcome.Valid).value

        repo.startApkDownloadAndVerification(this, context, releaseOverride = release)
        delay(80L)
        repo.cancelActiveDownload()
        delay(50L)

        assertEquals(ApkDownloadPhase.CANCELLED, repo.downloadState.value.phase)
        val partFile = File(verifier.updatesDirectory(), "Veylo-v1.1.2.apk.part")
        assertFalse(partFile.exists())
    }

    @Test
    fun `local data export preserves Room DB subscriptions and settings without mutation`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, RssIdeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val settingsStore = SettingsDataStore(context)
        db.accountDao().upsert(
            AccountEntity(
                localAccountId = "guest",
                oauthSubject = null,
                username = null,
                displayName = "Guest",
                avatarUrl = null,
                coverUrl = null,
                bio = null,
                website = null,
                profileUrl = null,
                locale = null,
                lastProfileSync = null,
                guestAccount = true
            )
        )
        db.subscriptionDao().insert(
            SubscriptionEntity(
                ownerAccountId = "guest",
                username = "ilove",
                rssUrl = "https://s.eus/ilove/feed.xml",
                notificationsEnabled = true,
                lastSyncAttempt = null,
                lastSuccessfulSync = null,
                etag = null,
                lastModified = null,
                feedStatus = FeedStatus.ACTIVE,
                initialSyncCompleted = true,
                archived = false,
                createdAt = 1_700_000_000_000L
            )
        )

        val exporter = LocalDataExporter(context, db, settingsStore)
        val exported = exporter.buildExportJson("guest")
        assertTrue(exported.contains("ilove"))
        assertTrue(exported.contains("https://s.eus/ilove/feed.xml"))
        // Database rows remain completely untouched
        assertEquals(1, db.subscriptionDao().getActiveCount("guest"))
        assertNotNull(db.accountDao().getAccount("guest"))
        db.close()
    }

    private fun releaseJson(
        tag: String,
        apkName: String?,
        downloadUrl: String = "https://github.com/iloveddev/veylo-releases/releases/download/$tag/$apkName"
    ): String {
        val assetsBlock = if (apkName != null) {
            """
            [
              {
                "name": "$apkName",
                "browser_download_url": "$downloadUrl",
                "size": 10485760,
                "digest": "sha256:${"e".repeat(64)}",
                "content_type": "application/vnd.android.package-archive"
              }
            ]
            """.trimIndent()
        } else {
            "[]"
        }
        return """
            {
              "tag_name": "$tag",
              "name": "Veylo $tag",
              "body": "- Improved stability\n- Security fix",
              "published_at": "2026-11-29T12:00:00Z",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/iloveddev/veylo-releases/releases/tag/$tag",
              "assets": $assetsBlock
            }
        """.trimIndent()
    }
}
