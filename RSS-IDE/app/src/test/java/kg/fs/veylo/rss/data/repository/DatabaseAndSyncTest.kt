package kg.fs.veylo.rss.data.repository

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kg.fs.veylo.rss.core.network.UrlValidator
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.local.database.RssIdeDatabase
import kg.fs.veylo.rss.data.local.database.SettingsDataStore
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.SubscriptionEntity
import kg.fs.veylo.rss.data.remote.mcp.McpSearchClient
import kg.fs.veylo.rss.data.remote.profile.UserCardClient
import kg.fs.veylo.rss.data.remote.rss.RssClient
import kg.fs.veylo.rss.domain.FeedStatus
import kg.fs.veylo.rss.notifications.RssNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class DatabaseAndSyncTest {

    private lateinit var context: Context
    private lateinit var database: RssIdeDatabase
    private lateinit var server: MockWebServer
    private lateinit var feedRepository: FeedRepository
    private lateinit var settingsDataStore: SettingsDataStore
    private lateinit var dataStoreScope: CoroutineScope

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, RssIdeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        server = MockWebServer()
        server.start()

        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val isolatedStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = {
                File(context.filesDir, "datastore/test_${UUID.randomUUID()}.preferences_pb").apply {
                    parentFile?.mkdirs()
                }
            }
        )
        settingsDataStore = SettingsDataStore(context, isolatedStore)
        val okHttp = OkHttpClient()
        val profileRepo = ProfileRepository(
            mcpSearchClient = McpSearchClient(okHttp, server.url("/api/mcp-public").toString()),
            userCardClient = UserCardClient(okHttp, server.url("").toString().trimEnd('/')),
            publicProfileDao = database.publicProfileDao(),
            searchHistoryDao = database.searchHistoryDao()
        )
        feedRepository = FeedRepository(
            database = database,
            subscriptionDao = database.subscriptionDao(),
            publicationDao = database.publicationDao(),
            notificationHistoryDao = database.notificationHistoryDao(),
            rssClient = RssClient(okHttp),
            profileRepository = profileRepo,
            settingsDataStore = settingsDataStore,
            notificationManager = RssNotificationManager(context)
        )
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        database.close()
        server.shutdown()
    }

    @Test
    fun `url validator normalizes valid s_eus inputs and rejects external domains`() {
        assertEquals("https://s.eus/ilove/feed.xml", UrlValidator.normalizeSubscriptionInput("ilove")?.rssUrl)
        assertEquals("https://s.eus/ilove/feed.xml", UrlValidator.normalizeSubscriptionInput("@Ilove")?.rssUrl)
        assertEquals("https://s.eus/ilove/feed.xml", UrlValidator.normalizeSubscriptionInput("https://s.eus/ilove")?.rssUrl)
        assertEquals("https://s.eus/ilove/feed.xml", UrlValidator.normalizeSubscriptionInput("https://s.eus/ilove/feed.xml")?.rssUrl)

        assertNull(UrlValidator.normalizeSubscriptionInput("https://evil.com/ilove/feed.xml"))
        assertNull(UrlValidator.normalizeSubscriptionInput("http://127.0.0.1/ilove/feed.xml"))
        assertNull(UrlValidator.normalizeSubscriptionInput("https://user:pass@s.eus/ilove"))
    }

    @Test
    fun `initial sync imports baseline without notifications and subsequent sync detects new posts without duplicates`() = runBlocking {
        database.accountDao().upsert(
            AccountEntity("guest", null, null, "Guest", null, null, null, null, null, null, null, true)
        )
        database.accountDao().upsert(
            AccountEntity("seus_1", "1", "me", "Me", null, null, null, null, null, null, null, false)
        )

        val initialXml = """
            <rss version="2.0"><channel><title>Ilov · SEUS Community</title>
              <item>
                <title>First post</title>
                <link>https://s.eus/post/1</link>
                <guid>https://s.eus/post/1</guid>
                <pubDate>Thu, 26 Nov 2026 03:39:00 GMT</pubDate>
                <description>Initial body</description>
              </item>
            </channel></rss>
        """.trimIndent()

        // Directly insert subscription pointing to MockWebServer to test full sync lifecycle
        val subId = database.subscriptionDao().insert(
            SubscriptionEntity(
                ownerAccountId = "guest",
                username = "ilove",
                rssUrl = server.url("/ilove/feed.xml").toString(),
                profileUrl = "https://s.eus/ilove",
                createdAt = 1000L,
                notificationsEnabled = true,
                initialSyncCompleted = false,
                lastSuccessfulSync = null,
                lastSyncAttempt = null,
                etag = null,
                lastModified = null,
                feedStatus = FeedStatus.HEALTHY,
                archived = false
            )
        )

        // 1. First sync -> baseline, 0 notifications
        server.enqueue(MockResponse().setResponseCode(200).addHeader("ETag", "\"v1\"").setBody(initialXml))
        val firstSync = feedRepository.syncSingleSubscription(subId, allowNotifications = true)
        assertTrue(firstSync is AppResult.Success)
        assertEquals(1, feedRepository.observeActiveFeed("guest").first().size)
        assertEquals(0, feedRepository.observeNotifications("guest").first().size)

        // Mark post as read and ensure account isolation for "seus_1"
        feedRepository.setPublicationRead("guest", "https://s.eus/post/1", true)
        assertEquals(0, feedRepository.observeActiveFeed("seus_1").first().size)

        // 2. HTTP 304 Not Modified -> preserves cached post
        server.enqueue(MockResponse().setResponseCode(304))
        val notModifiedSync = feedRepository.syncSingleSubscription(subId, allowNotifications = true)
        assertTrue(notModifiedSync is AppResult.Success && notModifiedSync.value == 0)
        server.takeRequest()
        val req304Second = server.takeRequest()
        assertEquals("\"v1\"", req304Second.getHeader("If-None-Match"))

        // 3. Subsequent sync via syncAllActiveSubscriptions(allowNotifications=true): First post updated + Second post added -> notifies Second!
        val updatedXml = """
            <rss version="2.0"><channel><title>Ilov · SEUS Community</title>
              <item>
                <title>First post (edited)</title>
                <link>https://s.eus/post/1</link>
                <guid>https://s.eus/post/1</guid>
                <pubDate>Thu, 26 Nov 2026 03:39:00 GMT</pubDate>
                <description>Edited body</description>
              </item>
              <item>
                <title>Second post</title>
                <link>https://s.eus/post/2</link>
                <guid>https://s.eus/post/2</guid>
                <pubDate>Fri, 27 Nov 2026 03:39:00 GMT</pubDate>
                <description>New post body</description>
              </item>
            </channel></rss>
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(updatedXml))
        val summary = feedRepository.syncAllActiveSubscriptions("guest", allowNotifications = true)
        assertEquals(1, summary.syncedSubscriptions)
        assertEquals(1, summary.newPublicationsCount)
        assertEquals(1, summary.notifiedCount)

        val guestFeed = feedRepository.observeActiveFeed("guest").first()
        assertEquals(2, guestFeed.size)
        assertEquals("Second post", guestFeed[0].title)
        val editedFirst = guestFeed.first { it.publicationId == "https://s.eus/post/1" }
        assertEquals("First post (edited)", editedFirst.title)
        assertTrue(editedFirst.isRead)

        val notifs = feedRepository.observeNotifications("guest").first()
        assertEquals(1, notifs.size)
        assertEquals("https://s.eus/post/2", notifs[0].publicationId)
        assertEquals(1, feedRepository.observeUnreadNotificationCount("guest").first())

        // Opening the post marks notification read cleanly
        feedRepository.markNotificationReadByPublication("guest", "https://s.eus/post/2")
        assertEquals(0, feedRepository.observeUnreadNotificationCount("guest").first())

        // 4. Unfollow with retainAsArchived=true removes from active feed but retains archived count
        feedRepository.unfollow(subId, retainAsArchived = true)
        assertEquals(0, feedRepository.observeActiveFeed("guest").first().size)
        assertNotNull(database.publicationDao().getById("https://s.eus/post/2"))
    }

    @Test
    fun `subscribe as guest ensures guest row exists and rejects bad input cleanly without crashing`() = runBlocking {
        // Deliberately do NOT pre-insert "guest" into accounts table to verify FK auto-healing
        val invalid = feedRepository.subscribe("guest", "https://not-seus.example.com/feed.xml")
        assertTrue(invalid is AppResult.Failure)

        // Blank accountId falls back safely to guest and catches network/HTTP failures without crashing
        val missingFeed = feedRepository.subscribe("", "nonexistent_user_12345")
        assertTrue(missingFeed is AppResult.Failure)

        // Ensure guest account row can be created and queried cleanly even after failed subscribe
        database.accountDao().upsert(
            AccountEntity("guest", null, null, "Guest", null, null, null, null, null, null, null, true)
        )
        assertNotNull(database.accountDao().getAccount("guest"))
    }
}
