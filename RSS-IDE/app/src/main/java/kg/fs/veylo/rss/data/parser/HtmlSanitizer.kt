package kg.fs.veylo.rss.data.parser

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.InlineLinkSpan
import kg.fs.veylo.rss.domain.StyledRange
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.safety.Safelist
import java.net.URI

data class SanitizedHtmlResult(
    val blocks: List<ContentBlock>,
    val plainTextSummary: String,
    val mediaUrls: List<String>
)

object HtmlSanitizer {

    private val DANGEROUS_TAGS = setOf(
        "script", "style", "iframe", "frame", "frameset", "object",
        "embed", "applet", "form", "input", "button", "textarea",
        "select", "option", "meta", "link", "base", "svg", "math",
        "noscript", "template"
    )

    private val SAFE_PROTOCOLS = arrayOf("http", "https")

    private val BASE_SAFELIST: Safelist = Safelist.relaxed()
        .addTags("s", "del", "ins", "hr", "pre", "code", "blockquote", "span", "div", "table", "thead", "tbody", "tr", "th", "td")
        .addAttributes("a", "href", "title", "data-external-href")
        .addAttributes("img", "src", "alt", "title", "width", "height")
        .addAttributes("div", "class", "data-link-url", "data-reply-gated", "data-restricted")
        .addAttributes("span", "class")
        .addProtocols("a", "href", *SAFE_PROTOCOLS)
        .addProtocols("img", "src", *SAFE_PROTOCOLS)
        .removeTags(*DANGEROUS_TAGS.toTypedArray())

    fun sanitizeAndParse(
        rawHtml: String?,
        originalPostUrl: String? = null
    ): SanitizedHtmlResult {
        if (rawHtml.isNullOrBlank()) {
            return SanitizedHtmlResult(emptyList(), "", emptyList())
        }

        val doc: Document = Jsoup.parseBodyFragment(rawHtml, NetworkConfig.SEUS_ORIGIN)

        // Strip dangerous elements and all event handler / unsafe style attributes before safelist pass
        doc.select(DANGEROUS_TAGS.joinToString(",")).remove()
        for (el in doc.allElements) {
            val toRemove = el.attributes().asList()
                .map { it.key }
                .filter { key ->
                    val lower = key.lowercase()
                    lower.startsWith("on") || lower == "style" || lower == "srcdoc" || lower == "formaction"
                }
            toRemove.forEach { el.removeAttr(it) }
        }

        // Convert relative links/images prior to Cleaner so Safelist protocol check keeps valid HTTPS paths
        doc.select("a[href]").forEach { a ->
            val resolved = MediaUrlResolver.resolveSeusWebUrl(a.attr("href"))
            if (resolved != null) {
                a.attr("href", resolved)
            } else {
                a.removeAttr("href")
            }
        }
        doc.select("img[src]").forEach { img ->
            val resolved = MediaUrlResolver.resolveSeusWebUrl(img.attr("src"))
            if (resolved != null && !isTrackingPixel(img)) {
                img.attr("src", resolved)
            } else {
                img.remove()
            }
        }

        // Run Jsoup Safelist cleaner to guarantee strict allowlist enforcement
        val cleanedDoc = org.jsoup.safety.Cleaner(BASE_SAFELIST).clean(doc)
        val blocks = mutableListOf<ContentBlock>()
        val mediaUrls = linkedSetOf<String>()

        extractBlocks(cleanedDoc.body(), blocks, mediaUrls, originalPostUrl)

        val plainSummary = buildString {
            for (block in blocks) {
                when (block) {
                    is ContentBlock.Paragraph -> append(block.text).append(' ')
                    is ContentBlock.Heading -> append(block.text).append(' ')
                    is ContentBlock.Blockquote -> append(block.text).append(' ')
                    is ContentBlock.ListBlock -> block.items.forEach { append(it.text).append(' ') }
                    is ContentBlock.LinkCard -> append(block.title).append(" (").append(block.host).append(") ")
                    is ContentBlock.RestrictedNotice -> append(block.message).append(' ')
                    else -> Unit
                }
                if (length >= 260) break
            }
        }.trim().replace(Regex("\\s+"), " ").take(240)

        return SanitizedHtmlResult(
            blocks = blocks,
            plainTextSummary = plainSummary,
            mediaUrls = mediaUrls.toList()
        )
    }

    private fun extractBlocks(
        container: Element,
        out: MutableList<ContentBlock>,
        mediaUrls: MutableSet<String>,
        originalPostUrl: String?
    ) {
        for (child in container.childNodes()) {
            when (child) {
                is TextNode -> {
                    val txt = child.text().trim()
                    if (txt.isNotEmpty()) {
                        out += ContentBlock.Paragraph(txt)
                    }
                }
                is Element -> handleElement(child, out, mediaUrls, originalPostUrl)
            }
        }
    }

    private fun handleElement(
        el: Element,
        out: MutableList<ContentBlock>,
        mediaUrls: MutableSet<String>,
        originalPostUrl: String?
    ) {
        val tag = el.tagName().lowercase()
        val classNames = el.classNames()

        if (classNames.contains("link-card") || el.hasAttr("data-link-url")) {
            parseLinkCard(el)?.let { card ->
                out += card
                card.thumbnailUrl?.let { mediaUrls += it }
                return
            }
        }

        if (el.hasAttr("data-reply-gated") ||
            el.hasAttr("data-restricted") ||
            classNames.any { it.contains("reply-gated", ignoreCase = true) || it.contains("restricted", ignoreCase = true) }
        ) {
            val msg = el.text().trim().ifEmpty { "Reply-gated or restricted section on S.EUS" }
            out += ContentBlock.RestrictedNotice(message = msg, originalPostUrl = originalPostUrl)
            return
        }

        when (tag) {
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                val level = tag.substring(1).toIntOrNull() ?: 3
                val text = el.text().trim()
                if (text.isNotEmpty()) {
                    out += ContentBlock.Heading(level, text)
                }
            }
            "blockquote" -> {
                val paragraph = buildStyledParagraph(el)
                if (paragraph.text.isNotBlank()) {
                    out += ContentBlock.Blockquote(
                        text = paragraph.text,
                        styles = paragraph.styles,
                        links = paragraph.links
                    )
                }
            }
            "pre" -> {
                val codeText = el.text().trimEnd()
                if (codeText.isNotEmpty()) {
                    out += ContentBlock.CodeBlock(codeText)
                }
            }
            "ul", "ol" -> {
                val items = el.children()
                    .filter { it.tagName().equals("li", ignoreCase = true) }
                    .map { buildStyledParagraph(it) }
                    .filter { it.text.isNotBlank() }
                if (items.isNotEmpty()) {
                    out += ContentBlock.ListBlock(ordered = tag == "ol", items = items)
                }
            }
            "img" -> {
                val src = MediaUrlResolver.resolveSeusWebUrl(el.attr("src"))
                if (src != null) {
                    mediaUrls += src
                    out += ContentBlock.ImageBlock(
                        url = src,
                        alt = el.attr("alt").trim().takeIf { it.isNotEmpty() }
                    )
                }
            }
            "hr" -> out += ContentBlock.Divider
            "table" -> parseTable(el)?.let { out += it }
            "p" -> {
                // Extract standalone images inside paragraphs cleanly
                val imgs = el.select("img")
                val paragraph = buildStyledParagraph(el)
                if (paragraph.text.isNotBlank()) {
                    out += paragraph
                }
                for (img in imgs) {
                    val src = MediaUrlResolver.resolveSeusWebUrl(img.attr("src"))
                    if (src != null) {
                        mediaUrls += src
                        out += ContentBlock.ImageBlock(
                            url = src,
                            alt = img.attr("alt").trim().takeIf { it.isNotEmpty() }
                        )
                    }
                }
            }
            "div", "section", "article" -> {
                val hasBlockChildren = el.children().any {
                    it.tagName().lowercase() in setOf(
                        "p", "h1", "h2", "h3", "h4", "h5", "h6",
                        "blockquote", "pre", "ul", "ol", "div", "table", "hr"
                    ) || it.classNames().contains("link-card")
                }
                if (hasBlockChildren) {
                    extractBlocks(el, out, mediaUrls, originalPostUrl)
                } else {
                    val paragraph = buildStyledParagraph(el)
                    if (paragraph.text.isNotBlank()) {
                        out += paragraph
                    }
                    el.select("img").forEach { img ->
                        val src = MediaUrlResolver.resolveSeusWebUrl(img.attr("src"))
                        if (src != null) {
                            mediaUrls += src
                            out += ContentBlock.ImageBlock(src, img.attr("alt").trim().takeIf { it.isNotEmpty() })
                        }
                    }
                }
            }
            else -> {
                val paragraph = buildStyledParagraph(el)
                if (paragraph.text.isNotBlank()) {
                    out += paragraph
                }
            }
        }
    }

    private fun parseLinkCard(el: Element): ContentBlock.LinkCard? {
        val anchor = el.selectFirst("a")
        // Preserve S.EUS /external?url=... protection when present in href; otherwise validate data-external-href / data-link-url
        val hrefCandidate = anchor?.attr("href")?.takeIf { it.isNotBlank() }
        val externalCandidate = anchor?.attr("data-external-href")?.takeIf { it.isNotBlank() }
            ?: el.attr("data-link-url").takeIf { it.isNotBlank() }

        val targetUrl = MediaUrlResolver.resolveSeusWebUrl(hrefCandidate)
            ?: MediaUrlResolver.resolveSeusWebUrl(externalCandidate)
            ?: return null

        val hostFromEl = el.selectFirst(".link-card-host")?.text()?.trim()?.takeIf { it.isNotEmpty() }
        val hostFromUrl = externalCandidate?.let {
            runCatching { URI(it).host }.getOrNull()
        } ?: runCatching { URI(targetUrl).host }.getOrNull()
        val host = hostFromEl ?: hostFromUrl ?: NetworkConfig.SEUS_HOST

        val title = el.selectFirst(".link-card-title")?.text()?.trim()?.takeIf { it.isNotEmpty() }
            ?: anchor?.text()?.trim()?.takeIf { it.isNotEmpty() }
            ?: host

        val thumb = el.selectFirst("img")?.attr("src")?.let { MediaUrlResolver.resolveSeusWebUrl(it) }

        return ContentBlock.LinkCard(
            title = title,
            host = host,
            targetUrl = targetUrl,
            thumbnailUrl = thumb
        )
    }

    private fun parseTable(table: Element): ContentBlock.TableBlock? {
        val headerRow = table.select("thead tr").firstOrNull()
            ?: table.select("tr").firstOrNull { it.select("th").isNotEmpty() }
        val headers = headerRow?.select("th, td")?.map { it.text().trim() }.orEmpty()
        val bodyRows = table.select("tbody tr").ifEmpty { table.select("tr") }
            .filter { it != headerRow }
            .map { tr -> tr.select("td, th").map { it.text().trim() } }
            .filter { row -> row.any { it.isNotEmpty() } }

        if (headers.isEmpty() && bodyRows.isEmpty()) return null
        return ContentBlock.TableBlock(headers = headers, rows = bodyRows)
    }

    private fun buildStyledParagraph(root: Element): ContentBlock.Paragraph {
        val sb = StringBuilder()
        val styles = mutableListOf<StyledRange>()
        val links = mutableListOf<InlineLinkSpan>()

        fun walk(
            node: Node,
            bold: Boolean,
            italic: Boolean,
            underline: Boolean,
            strike: Boolean,
            code: Boolean,
            linkUrl: String?
        ) {
            when (node) {
                is TextNode -> {
                    val text = node.text()
                    if (text.isEmpty()) return
                    val start = sb.length
                    sb.append(text)
                    val end = sb.length
                    if (end > start) {
                        if (bold || italic || underline || strike || code) {
                            styles += StyledRange(start, end, bold, italic, underline, strike, code)
                        }
                        if (linkUrl != null) {
                            links += InlineLinkSpan(start, end, linkUrl)
                        }
                    }
                }
                is Element -> {
                    val tag = node.tagName().lowercase()
                    if (tag == "img") return
                    if (tag == "br") {
                        if (sb.isNotEmpty() && !sb.endsWith('\n')) sb.append('\n')
                        return
                    }
                    val nextLink = if (tag == "a") {
                        MediaUrlResolver.resolveSeusWebUrl(node.attr("href")) ?: linkUrl
                    } else {
                        linkUrl
                    }
                    for (child in node.childNodes()) {
                        walk(
                            node = child,
                            bold = bold || tag == "b" || tag == "strong",
                            italic = italic || tag == "i" || tag == "em",
                            underline = underline || tag == "u" || tag == "ins",
                            strike = strike || tag == "s" || tag == "del" || tag == "strike",
                            code = code || tag == "code",
                            linkUrl = nextLink
                        )
                    }
                }
            }
        }

        val rootTag = root.tagName().lowercase()
        val initialLink = if (rootTag == "a") {
            MediaUrlResolver.resolveSeusWebUrl(root.attr("href"))
        } else {
            null
        }
        val initialBold = rootTag == "b" || rootTag == "strong"
        val initialItalic = rootTag == "i" || rootTag == "em"
        val initialUnderline = rootTag == "u" || rootTag == "ins"
        val initialStrike = rootTag == "s" || rootTag == "del" || rootTag == "strike"
        val initialCode = rootTag == "code"

        for (child in root.childNodes()) {
            walk(
                node = child,
                bold = initialBold,
                italic = initialItalic,
                underline = initialUnderline,
                strike = initialStrike,
                code = initialCode,
                linkUrl = initialLink
            )
        }

        val normalized = sb.toString().trim()
        if (normalized.isEmpty()) return ContentBlock.Paragraph("")
        val leadingTrim = sb.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
        val maxEnd = normalized.length

        val adjustedStyles = styles.mapNotNull { s ->
            val start = (s.start - leadingTrim).coerceIn(0, maxEnd)
            val end = (s.end - leadingTrim).coerceIn(0, maxEnd)
            if (end > start) s.copy(start = start, end = end) else null
        }
        val adjustedLinks = links.mapNotNull { l ->
            val start = (l.start - leadingTrim).coerceIn(0, maxEnd)
            val end = (l.end - leadingTrim).coerceIn(0, maxEnd)
            if (end > start) l.copy(start = start, end = end) else null
        }

        return ContentBlock.Paragraph(
            text = normalized,
            styles = adjustedStyles,
            links = adjustedLinks
        )
    }

    private fun isTrackingPixel(img: Element): Boolean {
        val w = img.attr("width").trim().toIntOrNull()
        val h = img.attr("height").trim().toIntOrNull()
        return (w != null && w <= 1) || (h != null && h <= 1)
    }
}
