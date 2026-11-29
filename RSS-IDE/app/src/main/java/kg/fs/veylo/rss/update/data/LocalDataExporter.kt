package kg.fs.veylo.rss.update.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kg.fs.veylo.rss.data.local.database.RssIdeDatabase
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class LocalDataExportPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long,
    val appPackage: String,
    val accountId: String,
    val username: String?,
    val displayName: String?,
    val isGuest: Boolean,
    val languageTag: String,
    val themeMode: String,
    val syncInterval: String,
    val subscriptions: List<ExportedSubscription>,
    val publications: List<ExportedPublication>,
    val notificationHistoryCount: Int
)

@Serializable
data class ExportedSubscription(
    val username: String,
    val rssUrl: String,
    val notificationsEnabled: Boolean,
    val archived: Boolean,
    val createdAt: Long
)

@Serializable
data class ExportedPublication(
    val publicationId: String,
    val sourceUsername: String,
    val title: String,
    val canonicalUrl: String,
    val publishedAtMillis: Long?,
    val read: Boolean,
    val archived: Boolean
)

/**
 * Exports non-secret local Veylo user data (subscriptions, cached posts, safe settings)
 * into a portable JSON file without mutating or deleting the Room database or DataStore.
 */
class LocalDataExporter(
    private val context: Context,
    private val database: RssIdeDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val appContext = context.applicationContext
    private val json = Json { prettyPrint = true }

    suspend fun buildExportJson(accountId: String): String = withContext(Dispatchers.IO) {
        val account = database.accountDao().getAccount(accountId)
        val settings = settingsDataStore.settingsFlow.first()
        val subs = database.subscriptionDao().observeSubscriptionsWithMeta(accountId).first()
        val pubs = database.publicationDao().observeActiveFeed(accountId).first()
        val notifs = database.notificationHistoryDao().observeHistory(accountId).first()

        val payload = LocalDataExportPayload(
            exportedAtMillis = System.currentTimeMillis(),
            appPackage = appContext.packageName,
            accountId = accountId,
            username = account?.username,
            displayName = account?.displayName,
            isGuest = account?.guestAccount ?: true,
            languageTag = settings.appLanguage.tag,
            themeMode = settings.themeMode.name,
            syncInterval = settings.syncInterval.name,
            subscriptions = subs.map { row ->
                ExportedSubscription(
                    username = row.subscription.username,
                    rssUrl = row.subscription.rssUrl,
                    notificationsEnabled = row.subscription.notificationsEnabled,
                    archived = row.subscription.archived,
                    createdAt = row.subscription.createdAt
                )
            },
            publications = pubs.map { row ->
                ExportedPublication(
                    publicationId = row.publication.publicationId,
                    sourceUsername = row.publication.sourceUsername,
                    title = row.publication.title,
                    canonicalUrl = row.publication.canonicalUrl,
                    publishedAtMillis = row.publication.publishedAt,
                    read = row.readStatus,
                    archived = row.archivedStatus
                )
            },
            notificationHistoryCount = notifs.size
        )
        json.encodeToString(payload)
    }

    suspend fun exportAndShare(activityOrContext: Context, accountId: String): Boolean {
        val rawJson = runCatching { buildExportJson(accountId) }.getOrNull() ?: return false
        val exportFile = withContext(Dispatchers.IO) {
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "veylo-backup-${System.currentTimeMillis()}.json")
            file.writeText(rawJson, Charsets.UTF_8)
            file
        }

        val authority = "${appContext.packageName}.fileprovider"
        val uri = runCatching { FileProvider.getUriForFile(appContext, authority, exportFile) }.getOrNull()
            ?: return false

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Veylo local data backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Veylo backup").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (activityOrContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            activityOrContext.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
