package kg.fs.veylo.rss.ui.screens.publication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.DateTimeUtils
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.ui.PostTranslationUiState
import kg.fs.veylo.rss.ui.components.common.EmptyOrErrorState
import kg.fs.veylo.rss.ui.components.profile.PersonalizedDisplayName
import kg.fs.veylo.rss.ui.components.profile.UserAvatarWithEffect
import kg.fs.veylo.rss.ui.components.publication.SanitizedContentRenderer
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.GlassTopAppBar
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.liquidGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublicationDetailScreen(
    publication: FeedPublication?,
    allowNetworkImages: Boolean,
    translationState: PostTranslationUiState?,
    onToggleTranslation: (FeedPublication) -> Unit,
    onBack: () -> Unit,
    onMarkRead: (Boolean) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onOpenOriginalUrl: (String) -> Unit,
    onShare: (FeedPublication) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlassConfig.current

    LaunchedEffect(publication?.publicationId) {
        if (publication != null && !publication.isRead) {
            onMarkRead(true)
        }
    }

    val showingTranslated = translationState?.showTranslated == true && translationState.translated != null
    val displayTitle = if (showingTranslated) translationState!!.translated!!.title else publication?.title.orEmpty()
    val displaySummary = if (showingTranslated) translationState!!.translated!!.summary else publication?.summary.orEmpty()
    val displayBlocks = if (showingTranslated) translationState!!.translated!!.blocks else publication?.blocks.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (glass.enabled) Color.Transparent else scheme.background)
    ) {
        GlassTopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.publication_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                if (publication != null) {
                    IconButton(
                        onClick = { onToggleTranslation(publication) },
                        enabled = translationState?.isTranslating != true
                    ) {
                        if (translationState?.isTranslating == true) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = if (showingTranslated) {
                                    stringResource(R.string.publication_show_original)
                                } else {
                                    stringResource(R.string.publication_translate)
                                },
                                tint = if (showingTranslated) scheme.primary else scheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = { onMarkRead(!publication.isRead) }) {
                        Icon(
                            imageVector = if (publication.isRead) {
                                Icons.Rounded.MarkEmailUnread
                            } else {
                                Icons.Rounded.DoneAll
                            },
                            contentDescription = if (publication.isRead) {
                                stringResource(R.string.feed_mark_unread)
                            } else {
                                stringResource(R.string.feed_mark_read)
                            }
                        )
                    }
                    IconButton(onClick = { onShare(publication) }) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share))
                    }
                    IconButton(onClick = { onOpenOriginalUrl(publication.canonicalUrl) }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.action_open_original)
                        )
                    }
                }
            }
        )

        if (publication == null) {
            EmptyOrErrorState(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                title = stringResource(R.string.error_generic),
                body = ""
            )
        } else {
            val fullDate = when (publication.dateValidity) {
                DateValidity.EXACT -> DateTimeUtils.formatFullLocal(publication.publishedAtMillis)
                DateValidity.APPROXIMATE -> "${stringResource(R.string.feed_date_approximate)}: ${DateTimeUtils.formatFullLocal(publication.publishedAtMillis)}"
                DateValidity.UNAVAILABLE -> stringResource(R.string.feed_date_unavailable)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAuthor(publication.sourceUsername) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatarWithEffect(
                        avatarUrl = publication.authorAvatarUrl,
                        displayName = publication.authorDisplayName,
                        size = 44.dp,
                        allowNetworkImages = allowNetworkImages
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        PersonalizedDisplayName(
                            displayName = publication.authorDisplayName,
                            namePerk = publication.authorNamePerk,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "@${publication.sourceUsername}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = fullDate,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { onToggleTranslation(publication) },
                        enabled = translationState?.isTranslating != true,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = scheme.onSurface
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = when {
                                translationState?.isTranslating == true -> stringResource(R.string.publication_translating)
                                showingTranslated -> stringResource(R.string.publication_show_original)
                                else -> stringResource(R.string.publication_translate)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface
                        )
                    }
                }

                if (showingTranslated) {
                    Text(
                        text = stringResource(R.string.publication_translated_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)

                if (displayBlocks.isNotEmpty()) {
                    SanitizedContentRenderer(
                        blocks = displayBlocks,
                        allowNetworkImages = allowNetworkImages,
                        onOpenUrl = onOpenOriginalUrl,
                        compactMode = false
                    )
                } else if (displaySummary.isNotBlank()) {
                    Text(
                        text = displaySummary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface
                    )
                }

                if (publication.categories.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.publication_categories),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            publication.categories.forEach { cat ->
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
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
                }

                HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenOriginalUrl(publication.canonicalUrl) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.publication_source_link))
                    }
                    OutlinedButton(
                        onClick = { onShare(publication) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.height(46.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
