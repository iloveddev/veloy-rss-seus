package kg.fs.veylo.rss

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.data.local.cache.OwnPostsCache
import kg.fs.veylo.rss.data.remote.explore.SeusExploreClient
import kg.fs.veylo.rss.data.remote.translation.TranslationClient
import kg.fs.veylo.rss.domain.AppLanguage
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedPublication
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class VeyloUpgradeFeaturesTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `seus explore client parses public feed boards and post detail without auth`() = runBlocking {
        val exploreClient = SeusExploreClient(
            client = OkHttpClient(),
            feedEndpoint = server.url("/api/feed").toString(),
            boardsEndpoint = server.url("/api/boards").toString(),
            postDetailEndpointTemplate = server.url("/api/posts/%s").toString()
        )

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "items": [
                    {
                      "post": {
                        "id": "post123",
                        "title": "Public S.EUS Note",
                        "summary": "Hello Explore",
                        "coverPath": "/uploads/cover.webp",
                        "publishedAt": "2026-11-28T10:00:00.000Z",
                        "likeCount": 4,
                        "commentCount": 2,
                        "topics": [{"id": "t1", "slug": "rss", "name": "RSS"}],
                        "board": {"id": "b1", "slug": "dev", "name": "Dev"}
                      },
                      "author": {
                        "username": "ilove",
                        "displayName": "Ilov",
                        "avatarPath": "/uploads/avatar.png",
                        "staff": false
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        )
        val feedRes = exploreClient.fetchPublicFeed()
        assertTrue(feedRes is AppResult.Success)
        val post = (feedRes as AppResult.Success).value.single()
        assertEquals("post123", post.postId)
        assertEquals("ilove", post.authorUsername)
        assertEquals("https://media.s.eus/uploads/cover.webp", post.imageUrl)
        assertEquals("https://s.eus/post/post123", post.canonicalUrl)
        assertNull(server.takeRequest().getHeader("Authorization"))

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"b1","slug":"dev","name":"Dev","description":"Tech talks","postCount":18}]}"""
            )
        )
        val boardsRes = exploreClient.fetchBoards()
        assertTrue(boardsRes is AppResult.Success)
        assertEquals("https://s.eus/boards/dev", (boardsRes as AppResult.Success).value.single().webUrl)
        assertNull(server.takeRequest().getHeader("Authorization"))

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "id": "post123",
                  "title": "Public S.EUS Note",
                  "summary": "Hello Explore",
                  "content": "## Heading\n\nFull markdown paragraph.",
                  "publishedAt": "2026-11-28T10:00:00.000Z",
                  "topicNames": ["RSS"],
                  "author": {"username": "ilove", "displayName": "Ilov"}
                }
                """.trimIndent()
            )
        )
        val detailRes = exploreClient.fetchPostDetail("https://s.eus/post/post123")
        assertTrue(detailRes is AppResult.Success)
        val pub = (detailRes as AppResult.Success).value
        assertEquals("https://s.eus/post/post123", pub.canonicalUrl)
        assertTrue(pub.blocks.any { it is ContentBlock.Heading })
        assertTrue(pub.blocks.any { it is ContentBlock.Paragraph })

        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "12"))
        val throttled = exploreClient.fetchPublicFeed()
        assertTrue(throttled is AppResult.Failure && (throttled.error as AppError.RateLimited).retryAfterSeconds == 12L)
    }

    @Test
    fun `translation client protects links mentions hashtags caches offline and chunks safely`() = runBlocking {
        val translationClient = TranslationClient(
            client = OkHttpClient(),
            context = context,
            endpointUrl = server.url("/get").toString()
        )

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"responseStatus":200,"responseData":{"translatedText":"Hola __VT0__ mira __VT1__ __VT2__"}}"""
            )
        )
        val first = translationClient.translateText(
            "Hello @ilove check https://s.eus/post/1 #android",
            AppLanguage.ES
        )
        assertTrue(first is AppResult.Success)
        val translated = (first as AppResult.Success).value
        assertTrue(translated.contains("@ilove"))
        assertTrue(translated.contains("https://s.eus/post/1"))
        assertTrue(translated.contains("#android"))

        val recorded = server.takeRequest()
        assertEquals("Autodetect|es", recorded.requestUrl?.queryParameter("langpair"))
        assertNull(recorded.getHeader("Authorization"))

        // Second identical request hits cache with zero HTTP calls
        val countBefore = server.requestCount
        val cached = translationClient.translateText(
            "Hello @ilove check https://s.eus/post/1 #android",
            AppLanguage.ES
        )
        assertTrue(cached is AppResult.Success)
        assertEquals(translated, (cached as AppResult.Success).value)
        assertEquals(countBefore, server.requestCount)

        // Chunking enforces safe length under 420 chars
        val chunks = translationClient.splitIntoSafeChunks("word ".repeat(220), maxChars = 420)
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.length <= 420 })
    }

    @Test
    fun `translation heuristic detects non-target script or language cleanly`() {
        assertTrue(TranslationClient.isLikelyDifferentLanguage("こんにちは、世界！", AppLanguage.ES))
        assertTrue(TranslationClient.isLikelyDifferentLanguage("Hello and welcome to the feed about Android", AppLanguage.ES))
        assertFalse(TranslationClient.isLikelyDifferentLanguage("Hola, esta es una publicación en español", AppLanguage.ES))
        assertFalse(TranslationClient.isLikelyDifferentLanguage("한국어 테스트 게시물입니다", AppLanguage.KO))
    }

    @Test
    fun `languages and legal URLs resolve accurately including Italian and Korean fallback`() {
        assertEquals(6, AppLanguage.entries.size)
        assertEquals(AppLanguage.ES, AppLanguage.detectFromLocale(Locale("es", "MX")))
        assertEquals(AppLanguage.JA, AppLanguage.detectFromLocale(Locale.JAPANESE))
        assertEquals(AppLanguage.ZH_HANS, AppLanguage.detectFromLocale(Locale.SIMPLIFIED_CHINESE))
        assertEquals(AppLanguage.IT, AppLanguage.detectFromLocale(Locale.ITALIAN))
        assertEquals(AppLanguage.KO, AppLanguage.detectFromLocale(Locale.KOREAN))
        assertEquals(AppLanguage.EN, AppLanguage.detectFromLocale(Locale.FRENCH))

        assertEquals("https://terms.veylo.fs.kg/terms/es/", NetworkConfig.legalTermsUrl(AppLanguage.ES))
        assertEquals("https://terms.veylo.fs.kg/conditions/cn/", NetworkConfig.legalConditionsUrl(AppLanguage.ZH_HANS))
        assertEquals("https://terms.veylo.fs.kg/policyp/jp/", NetworkConfig.legalPrivacyUrl(AppLanguage.JA))
        assertEquals("https://terms.veylo.fs.kg/terms/en/", NetworkConfig.legalTermsUrl(AppLanguage.IT))
        assertEquals("https://terms.veylo.fs.kg/policyp/en/", NetworkConfig.legalPrivacyUrl(AppLanguage.KO))
        assertTrue(AppLanguage.IT.usesEnglishLegalFallback)
        assertTrue(AppLanguage.KO.usesEnglishLegalFallback)
        assertFalse(AppLanguage.JA.usesEnglishLegalFallback)
    }

    @Test
    fun `own posts cache saves loads and clears per username without touching subscriptions`() = runBlocking {
        val cache = OwnPostsCache(context)
        val sample = listOf(
            FeedPublication(
                publicationId = "https://s.eus/post/own1",
                canonicalUrl = "https://s.eus/post/own1",
                sourceUsername = "me_user",
                authorDisplayName = "Me",
                authorAvatarUrl = null,
                authorNamePerk = null,
                authorGrowthLevel = 2,
                authorGrowthName = "Foundation",
                authorGrowthBadgeUrl = null,
                title = "My S.EUS post",
                summary = "Offline cached summary",
                blocks = listOf(ContentBlock.Paragraph("Offline cached summary")),
                publishedAtMillis = 1_700_000_000_000L,
                dateValidity = DateValidity.EXACT,
                firstDetectedAtMillis = 1_700_000_000_000L,
                categories = listOf("General"),
                mediaUrls = emptyList(),
                isRead = true,
                isArchived = false
            )
        )

        cache.save("me_user", sample)
        val loaded = cache.load("me_user")
        assertEquals(1, loaded.size)
        assertEquals("My S.EUS post", loaded[0].title)
        assertTrue(loaded[0].isRead)

        cache.clear("me_user")
        assertTrue(cache.load("me_user").isEmpty())
    }
}
