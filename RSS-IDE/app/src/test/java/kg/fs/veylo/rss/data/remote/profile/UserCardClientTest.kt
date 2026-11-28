package kg.fs.veylo.rss.data.remote.profile

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.core.utils.ColorUtils
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserCardClientTest {

    private val client = UserCardClient(OkHttpClient())

    @Test
    fun `real user card fixture maps all fields and resolves media CDN URLs`() {
        val fixture = """
            {
              "growth": {
                "id": "newcomer",
                "level": 1,
                "name": "Qi Refining",
                "badge": {
                  "svgUrl": "https://s.eus/badges/reputation/v2/lv01-newcomer.svg",
                  "pngUrl": "https://s.eus/badges/reputation/v2/lv01-newcomer.png",
                  "motif": "Lingzhi"
                }
              },
              "username": "ilove",
              "displayName": "Ilov",
              "avatarPath": "0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/xrx6LOrMVyeV.webp",
              "coverPath": "0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/QUfa4e-qljBF.webp",
              "accountType": "standard",
              "staff": false,
              "namePerk": { "slug": "red-name", "color": "#f40254", "style": "solid" },
              "avatarEffect": { "slug": "avatar-aurora", "color": "#7c3aed", "style": "marquee" },
              "bio": "",
              "github": null,
              "website": null,
              "createdAt": "2026-11-01T02:38:44.045Z",
              "lastLoginAt": "2026-11-01T02:39:44.192Z",
              "badges": [{ "name": "Pathfinder", "text": "Guide", "icon": "medal", "style": "official" }],
              "managedBoards": [],
              "managedTopics": [],
              "stats": { "posts": 3, "followers": 2, "following": 1, "likesReceived": 1, "followersMasked": false },
              "isSelf": false,
              "following": false,
              "viewerSignedIn": false
            }
        """.trimIndent()

        val result = client.parseUserCard(fixture, "ilove", 1000L)
        assertTrue(result is AppResult.Success)
        val profile = (result as AppResult.Success).value

        assertEquals("ilove", profile.username)
        assertEquals("Ilov", profile.displayName)
        assertEquals("https://media.s.eus/0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/xrx6LOrMVyeV.webp", profile.avatarUrl)
        assertEquals("https://media.s.eus/0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/QUfa4e-qljBF.webp", profile.coverUrl)
        assertNull(profile.bio)
        assertNull(profile.github)
        assertNull(profile.website)
        assertEquals(1, profile.growthLevel)
        assertEquals("Qi Refining", profile.growthName)
        assertEquals("https://s.eus/badges/reputation/v2/lv01-newcomer.png", profile.growthBadgePngUrl)
        assertEquals(1, profile.badges.size)
        assertEquals("Pathfinder", profile.badges[0].name)
        assertEquals(3, profile.stats?.posts)
        assertEquals(2, profile.stats?.followers)
        assertFalse(profile.stats?.followersMasked ?: true)
    }

    @Test
    fun `masked followers suppresses follower count and handles missing optional fields`() {
        val json = """
            {
              "username": "maskeduser",
              "namePerk": { "slug": "unknown", "color": "javascript:alert(1)", "style": "blink" },
              "avatarEffect": { "slug": "custom", "color": "#123456", "style": "unknown-anim" },
              "stats": { "posts": 10, "followers": 999, "following": 5, "followersMasked": true }
            }
        """.trimIndent()

        val result = client.parseUserCard(json, "maskeduser", 1000L) as AppResult.Success
        val profile = result.value

        assertEquals("maskeduser", profile.displayName)
        assertNull(profile.avatarUrl)
        assertNull(profile.coverUrl)
        assertTrue(profile.stats?.followersMasked == true)
        assertNull(profile.stats?.followers)
        assertNull(ColorUtils.parseSafeHexColor(profile.namePerk?.color))
        assertNotNull(ColorUtils.parseSafeHexColor(profile.avatarEffect?.color))
    }

    @Test
    fun `media url resolver rejects path traversal and unsafe schemes`() {
        assertNull(MediaUrlResolver.resolve("../etc/passwd"))
        assertNull(MediaUrlResolver.resolve("javascript:alert(1)"))
        assertNull(MediaUrlResolver.resolve("http://media.s.eus/test.webp"))
        assertNull(MediaUrlResolver.resolve("data:image/png;base64,AAAA"))
        assertEquals(
            "https://media.s.eus/a/b/c.webp",
            MediaUrlResolver.resolve("/a/b/c.webp")
        )
    }
}
