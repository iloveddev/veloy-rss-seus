package kg.fs.veylo.rss.ui.components.profile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.core.utils.ColorUtils
import kg.fs.veylo.rss.domain.AvatarEffect
import kg.fs.veylo.rss.domain.NamePerk
import kg.fs.veylo.rss.domain.ProfileBadge
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig

@Composable
fun UserAvatarWithEffect(
    avatarUrl: String?,
    displayName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    avatarEffect: AvatarEffect? = null,
    allowNetworkImages: Boolean = true
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    val cornerRadius = (size * 0.20f).coerceIn(6.dp, 12.dp)
    val outerShape = RoundedCornerShape(cornerRadius)
    val innerShape = RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp))

    val effectColor = if (glass.profileEffectsEnabled) {
        ColorUtils.parseSafeHexColor(avatarEffect?.color)
    } else {
        null
    }

    val ringWidth = if (effectColor != null) 2.dp else 1.dp
    val pulseAlpha = if (
        effectColor != null &&
        glass.profileEffectsEnabled &&
        !glass.reducedAnimations &&
        avatarEffect?.style.equals("marquee", ignoreCase = true)
    ) {
        val transition = rememberInfiniteTransition(label = "avatarShimmer")
        val alpha by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmerAlpha"
        )
        alpha
    } else {
        1f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (effectColor != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = ringWidth,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                effectColor.copy(alpha = pulseAlpha),
                                scheme.tertiary.copy(alpha = 0.75f * pulseAlpha),
                                effectColor.copy(alpha = 0.85f * pulseAlpha)
                            )
                        ),
                        shape = outerShape
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, scheme.outlineVariant, outerShape)
            )
        }

        val innerSize = size - (ringWidth * 2 + 2.dp)
        val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(innerShape)
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            if (!avatarUrl.isNullOrBlank() && allowNetworkImages) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(avatarUrl)
                        .crossfade(!glass.reducedAnimations)
                        .build(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun PersonalizedDisplayName(
    displayName: String,
    namePerk: NamePerk?,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    val parsedColor = if (glass.profileEffectsEnabled &&
        (namePerk?.style.isNullOrBlank() || namePerk?.style.equals("solid", ignoreCase = true))
    ) {
        ColorUtils.parseSafeHexColor(namePerk?.color)?.let {
            ColorUtils.ensureReadableOnSurface(it, glass.isDark)
        }
    } else {
        null
    }

    Text(
        text = displayName,
        style = style,
        color = parsedColor ?: scheme.onSurface,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun MinimalistMicroBadge(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val glass = LocalGlassConfig.current
    val bgAlpha = if (glass.isDark) 0.14f else 0.10f
    val borderAlpha = if (glass.isDark) 0.45f else 0.35f
    val textColor = ColorUtils.ensureReadableOnSurface(accentColor, glass.isDark)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = accentColor.copy(alpha = bgAlpha),
        border = BorderStroke(1.dp, accentColor.copy(alpha = borderAlpha))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GrowthLevelLine(
    growthLevel: Int?,
    growthName: String?,
    growthBadgePngUrl: String?,
    allowNetworkImages: Boolean,
    modifier: Modifier = Modifier
) {
    if (growthLevel == null && growthName.isNullOrBlank()) return
    val scheme = MaterialTheme.colorScheme
    val label = when {
        growthLevel != null && !growthName.isNullOrBlank() ->
            stringResource(R.string.profile_level_format, growthLevel, growthName)
        !growthName.isNullOrBlank() -> growthName
        else -> "Lv. $growthLevel"
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!growthBadgePngUrl.isNullOrBlank() && allowNetworkImages) {
            AsyncImage(
                model = growthBadgePngUrl,
                contentDescription = growthName,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MilitaryTech,
                contentDescription = null,
                tint = Color(0xFFEAB308),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = scheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReputationAndBadgesRow(
    growthLevel: Int?,
    growthName: String?,
    growthBadgePngUrl: String?,
    staff: Boolean,
    badges: List<ProfileBadge>,
    allowNetworkImages: Boolean,
    modifier: Modifier = Modifier,
    showGrowthInline: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val hasGrowth = showGrowthInline && (growthLevel != null || !growthName.isNullOrBlank())
    if (!hasGrowth && !staff && badges.isEmpty()) return

    val badgePalette = listOf(
        Color(0xFFA855F7), // violet
        Color(0xFFEAB308), // amber
        Color(0xFF9CA3AF), // neutral slate
        Color(0xFF10B981), // emerald
        Color(0xFF38BDF8)  // sky
    )

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (staff) {
            MinimalistMicroBadge(
                label = stringResource(R.string.profile_staff_badge),
                accentColor = Color(0xFFEAB308),
                leadingIcon = Icons.Rounded.VerifiedUser
            )
        }

        if (hasGrowth) {
            val label = when {
                growthLevel != null && !growthName.isNullOrBlank() ->
                    stringResource(R.string.profile_level_format, growthLevel, growthName)
                !growthName.isNullOrBlank() -> growthName
                else -> "Lv. $growthLevel"
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!growthBadgePngUrl.isNullOrBlank() && allowNetworkImages) {
                        AsyncImage(
                            model = growthBadgePngUrl,
                            contentDescription = growthName,
                            modifier = Modifier.size(13.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MilitaryTech,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurface
                    )
                }
            }
        }

        badges.forEachIndexed { idx, badge ->
            val label = if (!badge.text.isNullOrBlank()) {
                "${badge.name} · ${badge.text}"
            } else {
                badge.name
            }
            val parsedBadgeColor = ColorUtils.parseSafeHexColor(badge.style)
            val accent = parsedBadgeColor ?: badgePalette[idx % badgePalette.size]
            MinimalistMicroBadge(
                label = label,
                accentColor = accent
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineTabularStatsRow(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (label, value) ->
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface
                        )
                    ) {
                        append(value)
                    }
                    append(" ")
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Normal,
                            color = scheme.onSurfaceVariant
                        )
                    ) {
                        append(label)
                    }
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun StatsGlassCard(
    title: String,
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                items.forEach { (label, value) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
