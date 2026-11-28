package kg.fs.veylo.rss.data.parser

import kg.fs.veylo.rss.domain.ContentBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlSanitizerTest {

    @Test
    fun `removes scripts, event handlers, forms, tracking pixels, and javascript urls`() {
        val dirty = """
            <p onclick="stealCookies()">Hello <strong>S.EUS</strong>!</p>
            <script>alert('xss')</script>
            <iframe src="https://evil.example/embed"></iframe>
            <form action="https://evil.example/steal"><input type="password"/></form>
            <a href="javascript:alert(1)">Bad Link</a>
            <a href="/post/42">Relative Safe Link</a>
            <img src="https://tracker.example/px.gif" width="1" height="1" />
            <img src="/media/photo.webp" alt="Photo" onerror="alert(2)" />
        """.trimIndent()

        val result = HtmlSanitizer.sanitizeAndParse(dirty, "https://s.eus/post/1")
        val allText = result.plainTextSummary

        assertFalse(allText.contains("alert"))
        assertFalse(allText.contains("stealCookies"))

        val paragraphs = result.blocks.filterIsInstance<ContentBlock.Paragraph>()
        assertTrue(paragraphs.any { it.text.contains("Hello S.EUS!") })

        val badLinks = paragraphs.flatMap { it.links }.filter { it.url.startsWith("javascript:") }
        assertTrue(badLinks.isEmpty())

        val safeLinks = paragraphs.flatMap { it.links }.map { it.url }
        assertTrue(safeLinks.contains("https://s.eus/post/42"))

        val images = result.blocks.filterIsInstance<ContentBlock.ImageBlock>()
        assertEquals(1, images.size)
        assertEquals("https://s.eus/media/photo.webp", images[0].url)
    }

    @Test
    fun `parses S_EUS link card preserving external redirect protection`() {
        val html = """
            <div class="link-card" data-link-url="https://idream.lat">
              <a href="/external?url=https%3A%2F%2Fidream.lat"
                 data-external-href="https://idream.lat">
                <span class="link-card-title">Domain</span>
                <span class="link-card-host">idream.lat</span>
              </a>
            </div>
        """.trimIndent()

        val result = HtmlSanitizer.sanitizeAndParse(html, "https://s.eus/post/10")
        val cards = result.blocks.filterIsInstance<ContentBlock.LinkCard>()
        assertEquals(1, cards.size)
        assertEquals("Domain", cards[0].title)
        assertEquals("idream.lat", cards[0].host)
        assertEquals("https://s.eus/external?url=https%3A%2F%2Fidream.lat", cards[0].targetUrl)
    }

    @Test
    fun `extracts restricted reply-gated section notice`() {
        val html = """
            <p>Public intro</p>
            <div class="reply-gated" data-reply-gated="true">Reply to view hidden content.</div>
        """.trimIndent()

        val result = HtmlSanitizer.sanitizeAndParse(html, "https://s.eus/post/99")
        val notices = result.blocks.filterIsInstance<ContentBlock.RestrictedNotice>()
        assertEquals(1, notices.size)
        assertEquals("Reply to view hidden content.", notices[0].message)
        assertEquals("https://s.eus/post/99", notices[0].originalPostUrl)
    }
}
