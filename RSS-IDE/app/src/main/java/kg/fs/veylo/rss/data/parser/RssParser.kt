package kg.fs.veylo.rss.data.parser

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.DateValidity
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.EntityResolver
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class ParsedRssChannel(
    val title: String,
    val displayName: String,
    val link: String?,
    val description: String?,
    val language: String?,
    val lastBuildDateMillis: Long?,
    val imageUrl: String?,
    val atomSelfUrl: String?,
    val items: List<ParsedRssItem>
)

data class ParsedRssItem(
    val publicationId: String,
    val canonicalUrl: String,
    val originalGuid: String?,
    val title: String,
    val rawDescription: String?,
    val rawContentEncoded: String?,
    val sanitizedSummary: String,
    val sanitizedBlocksJson: String,
    val mediaReferences: List<String>,
    val author: String?,
    val categories: List<String>,
    val publishedAtMillis: Long?,
    val dateValidity: DateValidity,
    val contentHash: String
)

class RssParseSecurityException(message: String) : SecurityException(message)
class RssMalformedException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

object RssParser {

    private const val MAX_NESTING_DEPTH = 48
    private val DOCTYPE_OR_ENTITY_REGEX = Regex("""<!(?:DOCTYPE|ENTITY)\b""", RegexOption.IGNORE_CASE)
    private val SUFFIX_REGEX = Regex("""\s*[·|•-]\s*S\.?EUS(?:\s+Community)?\s*$""", RegexOption.IGNORE_CASE)

    fun parse(
        xml: String,
        sourceUsername: String,
        blocksSerializer: (List<kg.fs.veylo.rss.domain.ContentBlock>) -> String
    ): ParsedRssChannel {
        val bytes = xml.toByteArray(Charsets.UTF_8)
        if (bytes.size > NetworkConfig.MAX_RSS_BYTES) {
            throw RssMalformedException("RSS document exceeds maximum allowed byte size")
        }

        val withoutCdata = stripCdataSections(xml)
        if (DOCTYPE_OR_ENTITY_REGEX.containsMatchIn(withoutCdata)) {
            throw RssParseSecurityException("DOCTYPE and ENTITY declarations are disallowed for XXE protection")
        }

        val factory = createSecureDocumentBuilderFactory()
        val builder = factory.newDocumentBuilder().apply {
            setEntityResolver(EntityResolver { _, _ ->
                // Return empty input source to block external entity resolution on all runtimes
                InputSource(StringReader(""))
            })
        }

        val document = try {
            builder.parse(ByteArrayInputStream(bytes))
        } catch (e: SAXException) {
            throw RssMalformedException("Malformed XML document", e)
        } catch (e: Exception) {
            throw RssMalformedException("Failed to parse XML document", e)
        }

        if (document.doctype != null) {
            throw RssParseSecurityException("DOCTYPE node detected in XML document")
        }

        val root = document.documentElement
            ?: throw RssMalformedException("Missing XML root element")
        if (!root.localNameOrTag.equals("rss", ignoreCase = true)) {
            throw RssMalformedException("Expected <rss> root element, found <${root.localNameOrTag}>")
        }

        enforceMaxDepth(root, 0)

        val channel = root.directChildElements("channel").firstOrNull()
            ?: throw RssMalformedException("Missing <channel> element in RSS feed")

        val rawChannelTitle = channel.firstChildText("title").orEmpty().trim()
        val displayName = rawChannelTitle
            .replace(SUFFIX_REGEX, "")
            .trim()
            .ifEmpty { sourceUsername }

        val channelLink = MediaUrlResolver.resolveSeusWebUrl(channel.firstChildText("link"))
        val channelDescription = channel.firstChildText("description")?.trim()?.takeIf { it.isNotEmpty() }
        val language = channel.firstChildText("language")?.trim()?.takeIf { it.isNotEmpty() }
        val lastBuildDate = DateTimeUtils.parseRssOrIsoDate(channel.firstChildText("lastBuildDate")).epochMillis
        val imageUrl = channel.directChildElements("image").firstOrNull()
            ?.firstChildText("url")
            ?.let { MediaUrlResolver.resolveSeusWebUrl(it) }
        val atomSelf = channel.directChildElements("link")
            .firstOrNull { el ->
                el.getAttribute("rel").equals("self", ignoreCase = true)
            }
            ?.getAttribute("href")
            ?.let { MediaUrlResolver.resolveSeusWebUrl(it) }

        val items = channel.directChildElements("item").mapNotNull { itemEl ->
            parseItem(itemEl, sourceUsername, blocksSerializer)
        }

        return ParsedRssChannel(
            title = rawChannelTitle.ifEmpty { displayName },
            displayName = displayName,
            link = channelLink,
            description = channelDescription,
            language = language,
            lastBuildDateMillis = lastBuildDate,
            imageUrl = imageUrl,
            atomSelfUrl = atomSelf,
            items = items
        )
    }

    private fun parseItem(
        itemEl: Element,
        sourceUsername: String,
        blocksSerializer: (List<kg.fs.veylo.rss.domain.ContentBlock>) -> String
    ): ParsedRssItem? {
        val rawTitle = itemEl.firstChildText("title")?.trim().orEmpty()
        val rawLink = itemEl.firstChildText("link")?.trim()
        val canonicalLink = normalizeCanonicalUrl(MediaUrlResolver.resolveSeusWebUrl(rawLink))
        val guid = itemEl.firstChildText("guid")?.trim()?.takeIf { it.isNotEmpty() }

        val rawPubDate = itemEl.firstChildText("pubDate")
            ?: itemEl.firstChildTextByLocalName("date")
        val parsedDate = DateTimeUtils.parseRssOrIsoDate(rawPubDate)

        val rawDescription = itemEl.firstChildText("description")?.trim()?.takeIf { it.isNotEmpty() }
        val rawContentEncoded = itemEl.firstChildTextByLocalName("encoded")?.trim()?.takeIf { it.isNotEmpty() }
        val author = (itemEl.firstChildText("author") ?: itemEl.firstChildTextByLocalName("creator"))
            ?.trim()?.takeIf { it.isNotEmpty() }

        val categories = itemEl.directChildElements("category")
            .mapNotNull { it.textContent?.trim()?.takeIf { c -> c.isNotEmpty() } }
            .distinct()

        val enclosuresAndMedia = mutableListOf<String>()
        itemEl.directChildElements("enclosure").forEach { enc ->
            MediaUrlResolver.resolveSeusWebUrl(enc.getAttribute("url"))?.let { enclosuresAndMedia += it }
        }
        itemEl.directChildElementsByLocalName("content").forEach { media ->
            MediaUrlResolver.resolveSeusWebUrl(media.getAttribute("url"))?.let { enclosuresAndMedia += it }
        }
        itemEl.directChildElementsByLocalName("thumbnail").forEach { media ->
            MediaUrlResolver.resolveSeusWebUrl(media.getAttribute("url"))?.let { enclosuresAndMedia += it }
        }

        val resolvedPostUrl = canonicalLink ?: MediaUrlResolver.resolveSeusWebUrl(guid) ?: ""
        val htmlToRender = rawContentEncoded ?: rawDescription ?: ""
        val sanitized = HtmlSanitizer.sanitizeAndParse(
            rawHtml = htmlToRender,
            originalPostUrl = resolvedPostUrl.ifEmpty { null }
        )

        val allMedia = (sanitized.mediaUrls + enclosuresAndMedia).distinct()
        val title = rawTitle.ifEmpty {
            sanitized.plainTextSummary.take(80).ifEmpty { return null }
        }

        val publicationId = when {
            !canonicalLink.isNullOrBlank() -> canonicalLink
            !guid.isNullOrBlank() -> "$sourceUsername::guid::$guid"
            else -> "$sourceUsername::fallback::${sha256("$sourceUsername|$title|${rawPubDate.orEmpty()}|${sanitized.plainTextSummary}")}"
        }

        val blocksJson = blocksSerializer(sanitized.blocks)
        val contentHash = sha256("$title|$blocksJson|${categories.joinToString(",")}|${allMedia.joinToString(",")}")

        return ParsedRssItem(
            publicationId = publicationId,
            canonicalUrl = resolvedPostUrl.ifEmpty { "${NetworkConfig.SEUS_ORIGIN}/$sourceUsername" },
            originalGuid = guid,
            title = title,
            rawDescription = rawDescription,
            rawContentEncoded = rawContentEncoded,
            sanitizedSummary = sanitized.plainTextSummary,
            sanitizedBlocksJson = blocksJson,
            mediaReferences = allMedia,
            author = author,
            categories = categories,
            publishedAtMillis = parsedDate.epochMillis,
            dateValidity = parsedDate.validity,
            contentHash = contentHash
        )
    }

    private fun normalizeCanonicalUrl(url: String?): String? {
        val clean = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val uri = URI(clean).normalize()
            URI(uri.scheme, uri.authority, uri.path, uri.query, null).toString()
        }.getOrNull()
    }

    private fun createSecureDocumentBuilderFactory(): DocumentBuilderFactory {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        runCatching { factory.isXIncludeAware = false }
        runCatching { factory.isExpandEntityReferences = false }
        runCatching { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        return factory
    }

    private fun enforceMaxDepth(node: Node, depth: Int) {
        if (depth > MAX_NESTING_DEPTH) {
            throw RssMalformedException("XML nesting depth exceeded safety limit ($MAX_NESTING_DEPTH)")
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                enforceMaxDepth(child, depth + 1)
            }
        }
    }

    private fun stripCdataSections(input: String): String {
        return input.replace(Regex("""<!\[CDATA\[.*?]]>""", RegexOption.DOT_MATCHES_ALL), "")
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private val Element.localNameOrTag: String
        get() = localName ?: tagName

    private fun Element.directChildElements(name: String): List<Element> {
        val result = mutableListOf<Element>()
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.tagName.equals(name, ignoreCase = true)) {
                result += node
            }
        }
        return result
    }

    private fun Element.directChildElementsByLocalName(local: String): List<Element> {
        val result = mutableListOf<Element>()
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.localNameOrTag.equals(local, ignoreCase = true)) {
                result += node
            }
        }
        return result
    }

    private fun Element.firstChildText(name: String): String? {
        return directChildElements(name).firstOrNull()?.textContent
    }

    private fun Element.firstChildTextByLocalName(local: String): String? {
        return directChildElementsByLocalName(local).firstOrNull()?.textContent
    }
}
