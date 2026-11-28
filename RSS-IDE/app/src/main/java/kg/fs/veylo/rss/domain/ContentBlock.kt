package kg.fs.veylo.rss.domain

import kotlinx.serialization.Serializable

@Serializable
data class InlineLinkSpan(
    val start: Int,
    val end: Int,
    val url: String
)

@Serializable
data class StyledRange(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val code: Boolean = false
)

@Serializable
sealed class ContentBlock {
    @Serializable
    data class Paragraph(
        val text: String,
        val styles: List<StyledRange> = emptyList(),
        val links: List<InlineLinkSpan> = emptyList()
    ) : ContentBlock()

    @Serializable
    data class Heading(
        val level: Int,
        val text: String
    ) : ContentBlock()

    @Serializable
    data class Blockquote(
        val text: String,
        val styles: List<StyledRange> = emptyList(),
        val links: List<InlineLinkSpan> = emptyList()
    ) : ContentBlock()

    @Serializable
    data class CodeBlock(
        val code: String
    ) : ContentBlock()

    @Serializable
    data class ListBlock(
        val ordered: Boolean,
        val items: List<Paragraph>
    ) : ContentBlock()

    @Serializable
    data class ImageBlock(
        val url: String,
        val alt: String? = null
    ) : ContentBlock()

    @Serializable
    data class TableBlock(
        val headers: List<String>,
        val rows: List<List<String>>
    ) : ContentBlock()

    @Serializable
    data object Divider : ContentBlock()

    @Serializable
    data class LinkCard(
        val title: String,
        val host: String,
        val targetUrl: String,
        val thumbnailUrl: String? = null
    ) : ContentBlock()

    @Serializable
    data class RestrictedNotice(
        val message: String,
        val originalPostUrl: String? = null
    ) : ContentBlock()
}
