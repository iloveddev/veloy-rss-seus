package kg.fs.veylo.rss

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kg.fs.veylo.rss.auth.AuthRepository
import kg.fs.veylo.rss.core.network.HttpClients
import kg.fs.veylo.rss.core.network.NetworkMonitor
import kg.fs.veylo.rss.core.security.AndroidSecureTokenStorage
import kg.fs.veylo.rss.core.security.SecureTokenStorage
import kg.fs.veylo.rss.data.local.cache.OwnPostsCache
import kg.fs.veylo.rss.data.local.database.RssIdeDatabase
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.remote.explore.SeusExploreClient
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.data.remote.oauth.OAuthClient
import kg.fs.veylo.rss.data.remote.profile.UserCardClient
import kg.fs.veylo.rss.data.remote.rss.RssClient
import kg.fs.veylo.rss.data.remote.translation.TranslationClient
import kg.fs.veylo.rss.data.repository.FeedRepository
import kg.fs.veylo.rss.data.repository.ProfileRepository
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kg.fs.veylo.rss.sync.SyncScheduler
import kg.fs.veylo.rss.update.data.ApkVerifierAndInstaller
import kg.fs.veylo.rss.update.data.GitHubUpdateClient
import kg.fs.veylo.rss.update.data.LocalDataExporter
import kg.fs.veylo.rss.update.data.UpdateCacheStore
import kg.fs.veylo.rss.update.data.UpdateRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val httpClients = HttpClients()
    val networkMonitor = NetworkMonitor(appContext)
    val settingsDataStore = SettingsDataStore(appContext)
    val database: RssIdeDatabase = RssIdeDatabase.create(appContext)
    val tokenStorage: SecureTokenStorage = AndroidSecureTokenStorage(appContext)
    val notificationManager = RssNotificationManager(appContext)
    val syncScheduler = SyncScheduler(appContext)

    val mcpSearchClient = McpSearchClient(httpClients.mcpClient)
    val userCardClient = UserCardClient(httpClients.userCardClient)
    val rssClient = RssClient(httpClients.rssClient)
    val oauthClient = OAuthClient(httpClients.oauthClient)
    val seusExploreClient = SeusExploreClient(httpClients.userCardClient)
    val ownPostsCache = OwnPostsCache(appContext)
    val translationClient = TranslationClient(httpClients.translationClient, appContext)

    val profileRepository = ProfileRepository(
        mcpSearchClient = mcpSearchClient,
        userCardClient = userCardClient,
        publicProfileDao = database.publicProfileDao(),
        searchHistoryDao = database.searchHistoryDao(),
        accountDao = database.accountDao()
    )

    val feedRepository = FeedRepository(
        database = database,
        subscriptionDao = database.subscriptionDao(),
        publicationDao = database.publicationDao(),
        notificationHistoryDao = database.notificationHistoryDao(),
        rssClient = rssClient,
        profileRepository = profileRepository,
        settingsDataStore = settingsDataStore,
        notificationManager = notificationManager,
        accountDao = database.accountDao()
    )

    val authRepository = AuthRepository(
        oauthClient = oauthClient,
        tokenStorage = tokenStorage,
        accountDao = database.accountDao(),
        subscriptionDao = database.subscriptionDao(),
        settingsDataStore = settingsDataStore,
        profileRepository = profileRepository,
        feedRepository = feedRepository
    )

    val updateCacheStore = UpdateCacheStore(appContext)
    val gitHubUpdateClient = GitHubUpdateClient(httpClients.githubClient)
    val apkVerifierAndInstaller = ApkVerifierAndInstaller(appContext)
    val localDataExporter = LocalDataExporter(
        context = appContext,
        database = database,
        settingsDataStore = settingsDataStore
    )
    val updateRepository = UpdateRepository(
        client = gitHubUpdateClient,
        cacheStore = updateCacheStore,
        verifierAndInstaller = apkVerifierAndInstaller
    )

    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(appContext)
            .okHttpClient(httpClients.mediaClient)
            .crossfade(true)
            .respectCacheHeaders(true)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve("coil_media_cache"))
                    .maxSizeBytes(96L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
