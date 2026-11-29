package kg.fs.veylo.rss.ui.components.publication

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kg.fs.veylo.rss.ui.PostTranslationUiState
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusPalette
import kg.fs.veylo.rss.ui.theme.liquidGlass
import kg.fs.veylo.rss.ui.theme.seusPressScale
import kg.fs.veylo.rss.ui.theme.seusSlideUpEntrance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreadsPublicationItem(
    publication: FeedPublication,
    allowNetworkImages: Boolean,
    onOpenAuthor: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenOriginal: (String) -> Unit,
    onShare: (FeedPublication) -> Unit,
    modifier: Modifier = Modifier,
    translationState: PostTranslationUiState? = null,
    onToggleTranslation: (() -> Unit)? = null
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(publication.publicationId) { mutableStateOf(false) }
    val rowInteraction = remember { MutableInteractionSource() }

    val showingTranslated = translationState?.showTranslated == true && translationState.translated != null
    val activeTitle = if (showingTranslated) translationState!!.translated!!.title else publication.title
    val activeSummary = if (showingTranslated) translationState!!.translated!!.summary else publication.summary
    val activeBlocks = if (showingTranslated) translationState!!.translated!!.blocks else publication.blocks

    val timeLabel = when (publication.dateValidity) {
        DateValidity.EXACT -> DateTimeUtils.formatCompactLocal(publication.publishedAtMillis)
        DateValidity.APPROXIMATE -> "~" + DateTimeUtils.formatCompactLocal(publication.publishedAtMillis)
        DateValidity.UNAVAILABLE -> stringResource(R.string.feed_date_unavailable)
    }

    val unreadTintOverride = if (!publication.isRead) {
        if (glass.isDark) Color(0xFF282217) else Color(0xFFFFFAEC)
    } else {
        null
    }

    val cardModifier = if (glass.enabled) {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .seusSlideUpEntrance(key = publication.publicationId)
            .seusPressScale(rowInteraction, pressedScale = 0.988f)
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                tintOverride = unreadTintOverride
            )
            .clickable(
                interactionSource = rowInteraction,
                indication = androidx.compose.material3.ripple()
            ) { onOpenDetail(publication.publicationId) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .animateContentSize()
    } else {
        val unreadBg = if (!publication.isRead) {
            val baseTint = if (glass.isDark) SeusPalette.UnreadTintDark else SeusPalette.UnreadTintLight
            baseTint.copy(alpha = if (glass.isDark) 0.28f else 0.40f)
        } else {
            Color.Transparent
        }
        modifier
            .fillMaxWidth()
            .seusSlideUpEntrance(key = publication.publicationId)
            .seusPressScale(rowInteraction, pressedScale = 0.992f)
            .background(unreadBg)
            .clickable(
                interactionSource = rowInteraction,
                indication = androidx.compose.material3.ripple()
            ) { onOpenDetail(publication.publicationId) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .animateContentSize()
    }

    Column(
        modifier = cardModifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarWithEffect(
                avatarUrl = publication.authorAvatarUrl,
                displayName = publication.authorDisplayName,
                size = 38.dp,
                allowNetworkImages = allowNetworkImages,
                modifier = Modifier.clickable { onOpenAuthor(publication.sourceUsername) }
            )
            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenAuthor(publication.sourceUsername) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PersonalizedDisplayName(
                        displayName = publication.authorDisplayName,
                        namePerk = publication.authorNamePerk,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!publication.authorGrowthName.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .liquidGlass(shape = RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = publication.authorGrowthName,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!publication.isRead) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(scheme.onSurface)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "@${publication.sourceUsername}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = activeTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface
        )

        if (showingTranslated) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.publication_translated_badge),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))

        val previewBlocks = if (expanded) activeBlocks else activeBlocks.take(3)
        if (previewBlocks.isNotEmpty()) {
            SanitizedContentRenderer(
                blocks = previewBlocks,
                allowNetworkImages = allowNetworkImages,
                onOpenUrl = onOpenOriginal,
                compactMode = !expanded
            )
        } else if (activeSummary.isNotBlank()) {
            Text(
                text = activeSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis
            )
        }

        val isExpandable = activeBlocks.size > 3 || activeSummary.length > 200
        if (isExpandable) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) {
                        stringResource(R.string.feed_read_less)
                    } else {
                        stringResource(R.string.feed_read_more)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.clickable { expanded = !expanded }
                )
                Text(
                    text = stringResource(R.string.feed_open_detail),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onOpenDetail(publication.publicationId) }
                )
            }
        }

        if (publication.categories.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                publication.categories.take(4).forEach { cat ->
                    Box(
                        modifier = Modifier
                            .liquidGlass(shape = RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "#$cat",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant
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
            if (onToggleTranslation != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            enabled = translationState?.isTranslating != true,
                            onClick = onToggleTranslation
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (translationState?.isTranslating == true) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = if (showingTranslated) scheme.onSurface else scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = when {
                            translationState?.isTranslating == true -> stringResource(R.string.publication_translating)
                            showingTranslated -> stringResource(R.string.publication_show_original)
                            else -> stringResource(R.string.publication_translate)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showingTranslated) scheme.onSurface else scheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
            }
            IconButton(
                onClick = { onShare(publication) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = { onOpenOriginal(publication.canonicalUrl) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.action_open_original),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
    if (!glass.enabled) {
        HorizontalDivider(
            thickness = 1.dp,
            color = scheme.outlineVariant
        )
    }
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
                    val annotated = buildStyledAnnotatedString(block, scheme.tertiary, onOpenUrl)
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface.copy(alpha = 0.90f),
                        maxLines = if (compactMode) 6 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                is ContentBlock.Heading -> {
                    val style = when (block.level) {
                        1, 2 -> MaterialTheme.typography.titleMedium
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
                    val annotated = buildStyledAnnotatedString(asPara, scheme.tertiary, onOpenUrl)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(14.dp))
                            .padding(vertical = 9.dp, horizontal = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(20.dp)
                                .background(scheme.tertiary.copy(alpha = 0.75f), RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
                is ContentBlock.CodeBlock -> {
                    GlassSurface(
                        shape = RoundedCornerShape(14.dp),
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
                                    color = scheme.onSurfaceVariant
                                )
                                Text(
                                    text = buildStyledAnnotatedString(item, scheme.tertiary, onOpenUrl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface.copy(alpha = 0.90f)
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
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(8.dp))
                                .background(scheme.surfaceContainer)
                                .clickable { onOpenUrl(block.url) }
                        )
                    }
                }
                is ContentBlock.TableBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(8.dp))
                            .horizontalScroll(rememberScrollState())
                    ) {
                        if (block.headers.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .background(scheme.surfaceContainer)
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
                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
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
    GlassSurface(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenUrl(card.targetUrl) }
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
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
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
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
    GlassSurface(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.feed_restricted_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface
                )
            }
            Text(
                text = notice.message.ifBlank { stringResource(R.string.feed_restricted_body) },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            notice.originalPostUrl?.let { url ->
                Text(
                    text = stringResource(R.string.action_open_original),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.clickable { onOpenUrl(url) }
                )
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
