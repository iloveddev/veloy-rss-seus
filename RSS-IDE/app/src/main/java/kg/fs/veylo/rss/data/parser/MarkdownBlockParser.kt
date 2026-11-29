package kg.fs.veylo.rss.data.parser

import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.InlineLinkSpan
import kg.fs.veylo.rss.domain.StyledRange

/**
 * Converts public S.EUS post bodies (Markdown, plain text, or HTML) into sanitized ContentBlock items
 * safely without raw HTML injection.
 */
object MarkdownBlockParser {

    private val HTML_TAG_REGEX = Regex("""<\s*(?:p|div|h[1-6]|blockquote|ul|ol|li|pre|img|br|table)\b""", RegexOption.IGNORE_CASE)
    private val HEADING_REGEX = Regex("""^(#{1,4})\s+(.+)$""")
    private val IMAGE_MD_REGEX = Regex("""^!\[([^\]]*)]\((https?://[^\s)]+|/[^\s)]+)\)$""")
    private val MD_LINK_REGEX = Regex("""\[([^\]]+)]\((https?://[^\s)]+|/[^\s)]+)\)""")
    private val RAW_URL_REGEX = Regex("""https?://[^\s<>"')\]]+""")
    private val ORDERED_LIST_REGEX = Regex("""^\d+\.\s+(.+)$""")
    private val UNORDERED_LIST_REGEX = Regex("""^[-*•]\s+(.+)$""")

    fun parseToBlocks(
        rawContent: String?,
        coverImageUrl: String? = null,
        canonicalPostUrl: String? = null
    ): List<ContentBlock> {
        val text = rawContent?.trim().orEmpty()
        val blocks = mutableListOf<ContentBlock>()

        if (text.isNotEmpty()) {
            if (HTML_TAG_REGEX.containsMatchIn(text)) {
                blocks += HtmlSanitizer.sanitizeAndParse(text, canonicalPostUrl).blocks
            } else {
                blocks += parseMarkdownOrPlainText(text)
            }
        }

        val resolvedCover = MediaUrlResolver.resolveMediaUrl(coverImageUrl)
        if (resolvedCover != null) {
            val alreadyHasCover = blocks.any { it is ContentBlock.ImageBlock && it.url == resolvedCover }
            if (!alreadyHasCover) {
                blocks.add(0, ContentBlock.ImageBlock(url = resolvedCover))
            }
        }
        return blocks
    }

    private fun parseMarkdownOrPlainText(source: String): List<ContentBlock> {
        val lines = source.replace("\r\n", "\n").split('\n')
        val out = mutableListOf<ContentBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i].trimEnd()
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                i++ // consume closing fence
                val code = codeLines.joinToString("\n").trimEnd()
                if (code.isNotEmpty()) {
                    out += ContentBlock.CodeBlock(code)
                }
                continue
            }

            if (trimmed == "---" || trimmed == "***") {
                out += ContentBlock.Divider
                i++
                continue
            }

            val imageMatch = IMAGE_MD_REGEX.matchEntire(trimmed)
            if (imageMatch != null) {
                val resolved = MediaUrlResolver.resolveMediaUrl(imageMatch.groupValues[2])
                if (resolved != null) {
                    out += ContentBlock.ImageBlock(
                        url = resolved,
                        alt = imageMatch.groupValues[1].trim().takeIf { it.isNotEmpty() }
                    )
                }
                i++
                continue
            }

            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                out += ContentBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim()
                )
                i++
                continue
            }

            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines += lines[i].trim().removePrefix(">").trim()
                    i++
                }
                val para = buildInlineParagraph(quoteLines.joinToString("\n"))
                if (para.text.isNotEmpty()) {
                    out += ContentBlock.Blockquote(
                        text = para.text,
                        styles = para.styles,
                        links = para.links
                    )
                }
                continue
            }

            if (UNORDERED_LIST_REGEX.matches(trimmed)) {
                val items = mutableListOf<ContentBlock.Paragraph>()
                while (i < lines.size) {
                    val m = UNORDERED_LIST_REGEX.matchEntire(lines[i].trim()) ?: break
                    items += buildInlineParagraph(m.groupValues[1].trim())
                    i++
                }
                if (items.isNotEmpty()) {
                    out += ContentBlock.ListBlock(ordered = false, items = items)
                }
                continue
            }

            if (ORDERED_LIST_REGEX.matches(trimmed)) {
                val items = mutableListOf<ContentBlock.Paragraph>()
                while (i < lines.size) {
                    val m = ORDERED_LIST_REGEX.matchEntire(lines[i].trim()) ?: break
                    items += buildInlineParagraph(m.groupValues[1].trim())
                    i++
                }
                if (items.isNotEmpty()) {
                    out += ContentBlock.ListBlock(ordered = true, items = items)
                }
                continue
            }

            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i].trim()
                if (cur.isEmpty() ||
                    cur.startsWith("```") ||
                    cur.startsWith(">") ||
                    HEADING_REGEX.matches(cur) ||
                    IMAGE_MD_REGEX.matches(cur) ||
                    UNORDERED_LIST_REGEX.matches(cur) ||
                    ORDERED_LIST_REGEX.matches(cur) ||
                    cur == "---" ||
                    cur == "***"
                ) {
                    break
                }
                paraLines += cur
                i++
            }
            val joined = paraLines.joinToString("\n").trim()
            if (joined.isNotEmpty()) {
                out += buildInlineParagraph(joined)
            }
        }
        return out
    }

    internal fun buildInlineParagraph(rawText: String): ContentBlock.Paragraph {
        val sb = StringBuilder()
        val links = mutableListOf<InlineLinkSpan>()
        val styles = mutableListOf<StyledRange>()

        var cursor = 0
        val matches = MD_LINK_REGEX.findAll(rawText).toList()
        for (m in matches) {
            if (m.range.first > cursor) {
                appendPlainWithRawUrls(rawText.substring(cursor, m.range.first), sb, links)
            }
            val label = m.groupValues[1]
            val url = MediaUrlResolver.resolveSeusWebUrl(m.groupValues[2])
            val start = sb.length
            sb.append(label)
            val end = sb.length
            if (url != null && end > start) {
                links += InlineLinkSpan(start, end, url)
            }
            cursor = m.range.last + 1
        }
        if (cursor < rawText.length) {
            appendPlainWithRawUrls(rawText.substring(cursor), sb, links)
        }

        // Preserve simple inline `code` spans cleanly without corrupting offsets
        val text = sb.toString()
        val codeRegex = Regex("""`([^`\n]+)`""")
        for (cm in codeRegex.findAll(text)) {
            if (cm.range.last + 1 <= text.length) {
                styles += StyledRange(
                    start = cm.range.first,
                    end = cm.range.last + 1,
                    code = true
                )
            }
        }

        return ContentBlock.Paragraph(
            text = text,
            styles = styles,
            links = links
        )
    }

    private fun appendPlainWithRawUrls(
        segment: String,
        sb: StringBuilder,
        links: MutableList<InlineLinkSpan>
    ) {
        val baseOffset = sb.length
        sb.append(segment)
        for (m in RAW_URL_REGEX.findAll(segment)) {
            val cleanedUrl = m.value.trimEnd('.', ',', ';', ')', ']')
            val resolved = MediaUrlResolver.resolveSeusWebUrl(cleanedUrl)
            if (resolved != null) {
                val start = baseOffset + m.range.first
                val end = baseOffset + m.range.first + cleanedUrl.length
                if (end > start) {
                    links += InlineLinkSpan(start, end, resolved)
                }
            }
        }
    }
}
