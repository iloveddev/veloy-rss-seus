package kg.fs.veylo.rss.data.parser

import kg.fs.veylo.rss.data.local.database.RoomConverters
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.DateValidity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RssParserTest {

    @Test
    fun `parses structural RSS 2_0 fixture with CDATA, categories, Unicode, and link card`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"
            xmlns:content="http://purl.org/rss/1.0/modules/content/"
            xmlns:dc="http://purl.org/dc/elements/1.1/"
            xmlns:atom="http://www.w3.org/2005/Atom">
              <channel>
                <title>Ilov · SEUS Community</title>
                <link>https://s.eus/ilove</link>
                <description>Example channel description</description>
                <language>en-US</language>
                <lastBuildDate>Thu, 26 Nov 2026 03:39:00 GMT</lastBuildDate>
                <image>
                  <url>https://media.s.eus/0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/xrx6LOrMVyeV.webp</url>
                  <title>Ilov · SEUS Community</title>
                  <link>https://s.eus/ilove</link>
                </image>
                <atom:link href="https://s.eus/ilove/feed.xml" rel="self" type="application/rss+xml"/>
                <item>
                  <title><![CDATA[Example publication]]></title>
                  <link>https://s.eus/post/2796710800365583952</link>
                  <guid isPermaLink="false">https://s.eus/post/2796710800365583952</guid>
                  <pubDate>Thu, 26 Nov 2026 03:39:00 GMT</pubDate>
                  <description><![CDATA[Publication summary]]></description>
                  <content:encoded><![CDATA[
                    <p>Complete publication content.</p>
                    <blockquote>Example quotation.</blockquote>
                  ]]></content:encoded>
                  <author>Ilov</author>
                  <category>工单求助</category>
                  <category>Example category</category>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val channel = RssParser.parse(xml, "ilove", RoomConverters::serializeBlocks)
        assertEquals("Ilov", channel.displayName)
        assertEquals("https://media.s.eus/0f/a7/0fa7c29f-6f82-4a29-9f1b-4652d9bdf26b/xrx6LOrMVyeV.webp", channel.imageUrl)
        assertEquals(1, channel.items.size)

        val item = channel.items[0]
        assertEquals("https://s.eus/post/2796710800365583952", item.publicationId)
        assertEquals("Example publication", item.title)
        assertEquals(DateValidity.EXACT, item.dateValidity)
        assertNotNull(item.publishedAtMillis)
        assertEquals(listOf("工单求助", "Example category"), item.categories)

        val blocks = RoomConverters.deserializeBlocks(item.sanitizedBlocksJson)
        assertTrue(blocks.any { it is ContentBlock.Paragraph && it.text.contains("Complete publication content.") })
        assertTrue(blocks.any { it is ContentBlock.Blockquote && it.text.contains("Example quotation.") })
    }

    @Test
    fun `invalid or missing dates mark DateValidity UNAVAILABLE without crashing`() {
        val xml = """
            <rss version="2.0">
              <channel>
                <title>Test</title>
                <item>
                  <title>Post without valid date</title>
                  <guid isPermaLink="false">guid-123</guid>
                  <pubDate>not-a-date</pubDate>
                  <description>Body text</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val channel = RssParser.parse(xml, "tester", RoomConverters::serializeBlocks)
        assertEquals(1, channel.items.size)
        assertEquals("tester::guid::guid-123", channel.items[0].publicationId)
        assertNull(channel.items[0].publishedAtMillis)
        assertEquals(DateValidity.UNAVAILABLE, channel.items[0].dateValidity)
    }

    @Test(expected = RssParseSecurityException::class)
    fun `xxe doctype and entity declaration is rejected`() {
        val malicious = """
            <?xml version="1.0"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <rss version="2.0"><channel><title>&xxe;</title></channel></rss>
        """.trimIndent()

        RssParser.parse(malicious, "attacker", RoomConverters::serializeBlocks)
    }

    @Test(expected = RssMalformedException::class)
    fun `malformed xml throws RssMalformedException`() {
        RssParser.parse("<rss><channel><title>Unclosed", "broken", RoomConverters::serializeBlocks)
    }
}
