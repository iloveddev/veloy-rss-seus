package kg.fs.veylo.rss.ui.components.publication

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreadsPublicationItem(
    publication: FeedPublication,
    allowNetworkImages: Boolean,
    onOpenAuthor: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenOriginal: (String) -> Unit,
    onShare: (FeedPublication) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(publication.publicationId) { mutableStateOf(false) }

    val timeLabel = when (publication.dateValidity) {
        DateValidity.EXACT -> DateTimeUtils.formatCompactLocal(publication.publishedAtMillis)
        DateValidity.APPROXIMATE -> "~" + DateTimeUtils.formatCompactLocal(publication.publishedAtMillis)
        DateValidity.UNAVAILABLE -> stringResource(R.string.feed_date_unavailable)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenDetail(publication.publicationId) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .animateContentSize()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            UserAvatarWithEffect(
                avatarUrl = publication.authorAvatarUrl,
                displayName = publication.authorDisplayName,
                size = 42.dp,
                allowNetworkImages = allowNetworkImages,
                modifier = Modifier.clickable { onOpenAuthor(publication.sourceUsername) }
            )
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenAuthor(publication.sourceUsername) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PersonalizedDisplayName(
                            displayName = publication.authorDisplayName,
                            namePerk = publication.authorNamePerk,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "@${publication.sourceUsername}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!publication.isRead) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(scheme.primary)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = publication.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface
                )

                Spacer(Modifier.height(6.dp))

                val previewBlocks = if (expanded) publication.blocks else publication.blocks.take(3)
                if (previewBlocks.isNotEmpty()) {
                    SanitizedContentRenderer(
                        blocks = previewBlocks,
                        allowNetworkImages = allowNetworkImages,
                        onOpenUrl = onOpenOriginal,
                        compactMode = !expanded
                    )
                } else if (publication.summary.isNotBlank()) {
                    Text(
                        text = publication.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val isExpandable = publication.blocks.size > 3 || publication.summary.length > 200
                if (isExpandable) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = { expanded = !expanded }) {
                            Text(
                                text = if (expanded) {
                                    stringResource(R.string.feed_read_less)
                                } else {
                                    stringResource(R.string.feed_read_more)
                                }
                            )
                        }
                        TextButton(onClick = { onOpenDetail(publication.publicationId) }) {
                            Text(stringResource(R.string.feed_open_detail))
                        }
                    }
                }

                if (publication.categories.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        publication.categories.take(4).forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = "#$cat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = { onShare(publication) }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { onOpenOriginal(publication.canonicalUrl) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.action_open_original),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
    HorizontalDivider(
        thickness = 0.6.dp,
        color = scheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
fun SanitizedContentRenderer(
    blocks: List<ContentBlock>,
    allowNetworkImages: Boolean,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is ContentBlock.Paragraph -> {
                    val annotated = buildStyledAnnotatedString(block, scheme.primary, onOpenUrl)
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        maxLines = if (compactMode) 6 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                is ContentBlock.Heading -> {
                    val style = when (block.level) {
                        1, 2 -> MaterialTheme.typography.titleLarge
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = block.text,
                        style = style,
                        color = scheme.onSurface
                    )
                }
                is ContentBlock.Blockquote -> {
                    val asPara = ContentBlock.Paragraph(block.text, block.styles, block.links)
                    val annotated = buildStyledAnnotatedString(asPara, scheme.primary, onOpenUrl)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.surfaceContainerLow)
                            .padding(vertical = 8.dp, horizontal = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .background(scheme.primary, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
                is ContentBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = scheme.onSurface,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }
                is ContentBlock.ListBlock -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEachIndexed { idx, item ->
                            val prefix = if (block.ordered) "${idx + 1}. " else "• "
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = prefix,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.primary
                                )
                                Text(
                                    text = buildStyledAnnotatedString(item, scheme.primary, onOpenUrl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface
                                )
                            }
                        }
                    }
                }
                is ContentBlock.ImageBlock -> {
                    if (allowNetworkImages) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(block.url)
                                .crossfade(!glass.reducedAnimations)
                                .build(),
                            contentDescription = block.alt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(scheme.surfaceContainerHigh)
                                .clickable { onOpenUrl(block.url) }
                        )
                    }
                }
                is ContentBlock.TableBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
                            .horizontalScroll(rememberScrollState())
                    ) {
                        if (block.headers.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .background(scheme.surfaceContainerHigh)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                block.headers.forEach { header ->
                                    Text(
                                        text = header,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                            }
                        }
                        block.rows.forEach { row ->
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                row.forEach { cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                ContentBlock.Divider -> {
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                }
                is ContentBlock.LinkCard -> {
                    LinkCardView(
                        card = block,
                        allowNetworkImages = allowNetworkImages,
                        onOpenUrl = onOpenUrl
                    )
                }
                is ContentBlock.RestrictedNotice -> {
                    RestrictedNoticeCard(
                        notice = block,
                        onOpenUrl = onOpenUrl
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkCardView(
    card: ContentBlock.LinkCard,
    allowNetworkImages: Boolean,
    onOpenUrl: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = { onOpenUrl(card.targetUrl) },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!card.thumbnailUrl.isNullOrBlank() && allowNetworkImages) {
                AsyncImage(
                    model = card.thumbnailUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.host,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RestrictedNoticeCard(
    notice: ContentBlock.RestrictedNotice,
    onOpenUrl: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.secondaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.feed_restricted_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSecondaryContainer
                )
            }
            Text(
                text = notice.message.ifBlank { stringResource(R.string.feed_restricted_body) },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSecondaryContainer
            )
            notice.originalPostUrl?.let { url ->
                TextButton(onClick = { onOpenUrl(url) }) {
                    Text(stringResource(R.string.action_open_original))
                }
            }
        }
    }
}

private fun buildStyledAnnotatedString(
    paragraph: ContentBlock.Paragraph,
    linkColor: androidx.compose.ui.graphics.Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString {
    return buildAnnotatedString {
        append(paragraph.text)
        paragraph.styles.forEach { range ->
            val start = range.start.coerceIn(0, paragraph.text.length)
            val end = range.end.coerceIn(start, paragraph.text.length)
            if (end > start) {
                val decoration = when {
                    range.underline && range.strikethrough -> TextDecoration.Underline + TextDecoration.LineThrough
                    range.underline -> TextDecoration.Underline
                    range.strikethrough -> TextDecoration.LineThrough
                    else -> null
                }
                addStyle(
                    SpanStyle(
                        fontWeight = if (range.bold) FontWeight.Bold else null,
                        fontStyle = if (range.italic) FontStyle.Italic else null,
                        textDecoration = decoration,
                        fontFamily = if (range.code) FontFamily.Monospace else null
                    ),
                    start = start,
                    end = end
                )
            }
        }
        paragraph.links.forEach { link ->
            val start = link.start.coerceIn(0, paragraph.text.length)
            val end = link.end.coerceIn(start, paragraph.text.length)
            if (end > start) {
                addLink(
                    LinkAnnotation.Url(
                        url = link.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        ),
                        linkInteractionListener = { _ -> onOpenUrl(link.url) }
                    ),
                    start,
                    end
                )
            }
        }
    }
}
