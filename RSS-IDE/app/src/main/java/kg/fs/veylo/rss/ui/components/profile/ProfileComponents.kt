package kg.fs.veylo.rss.ui.components.profile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kg.fs.veylo.rss.ui.theme.SeusMotion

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
    // Matches SEUS CSS --avatar-radius (crisp square-ish rounding) and --radius (8px on profile header)
    val cornerRadius = if (size >= 60.dp) 8.dp else 5.dp
    val outerShape = RoundedCornerShape(cornerRadius)
    val innerShape = RoundedCornerShape((cornerRadius - 1.5.dp).coerceAtLeast(3.dp))

    val effectColor = if (glass.profileEffectsEnabled) {
        ColorUtils.parseSafeHexColor(avatarEffect?.color)
    } else {
        null
    }

    val ringWidth = if (effectColor != null) 2.2.dp else 1.dp
    val animateComet = effectColor != null && glass.profileEffectsEnabled && !glass.reducedAnimations
    val sweepAngle = if (animateComet) {
        val transition = rememberInfiniteTransition(label = "avatarComet")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = SeusMotion.AVATAR_COMET_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cometAngle"
        )
        deg
    } else {
        0f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (effectColor != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = ringWidth.toPx()
                val cr = cornerRadius.toPx()
                val halfStroke = strokePx / 2f
                val rectTopLeft = Offset(halfStroke, halfStroke)
                val rectSize = Size(this.size.width - strokePx, this.size.height - strokePx)

                // Soft perimeter glow halo (avatar-fx-glow)
                drawRoundRect(
                    color = effectColor.copy(alpha = 0.24f),
                    topLeft = rectTopLeft,
                    size = rectSize,
                    cornerRadius = CornerRadius(cr, cr),
                    style = Stroke(width = strokePx * 1.9f)
                )

                // Orbiting comet stroke (avatar-fx-comet) or static tinted ring
                if (animateComet) {
                    rotate(degrees = sweepAngle, pivot = center) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                0.00f to effectColor.copy(alpha = 0.18f),
                                0.55f to effectColor.copy(alpha = 0.45f),
                                0.85f to effectColor,
                                0.96f to Color.White.copy(alpha = 0.92f),
                                1.00f to effectColor.copy(alpha = 0.18f)
                            ),
                            topLeft = rectTopLeft,
                            size = rectSize,
                            cornerRadius = CornerRadius(cr, cr),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                } else {
                    drawRoundRect(
                        color = effectColor.copy(alpha = 0.85f),
                        topLeft = rectTopLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(cr, cr),
                        style = Stroke(width = strokePx)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, scheme.outlineVariant, outerShape)
            )
        }

        val innerSize = size - (ringWidth * 2 + 1.5.dp)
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
    val rawColor = if (glass.profileEffectsEnabled) {
        ColorUtils.parseSafeHexColor(namePerk?.color)
    } else {
        null
    }

    val isShimmer = glass.profileEffectsEnabled &&
        rawColor != null &&
        namePerk?.style.equals("shimmer", ignoreCase = true)

    if (isShimmer && rawColor != null) {
        val shimmerProgress = if (glass.reducedAnimations) {
            -2f
        } else {
            val transition = rememberInfiniteTransition(label = "perkShine")
            val offset by transition.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = SeusMotion.PERK_SHIMMER_MS, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "perkShineOffset"
            )
            offset
        }

        val pillShape = RoundedCornerShape(6.dp)
        Box(
            modifier = modifier
                .clip(pillShape)
                .background(rawColor.copy(alpha = 0.90f))
                .drawWithContent {
                    drawContent()
                    if (shimmerProgress > -1f) {
                        val bandW = size.width * 0.45f
                        val startX = size.width * shimmerProgress - bandW
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.36f),
                                    Color.Transparent
                                ),
                                start = Offset(startX, 0f),
                                end = Offset(startX + bandW, size.height)
                            )
                        )
                    }
                }
                .padding(horizontal = 7.dp, vertical = 1.5.dp)
        ) {
            Text(
                text = displayName,
                style = style,
                color = Color.White,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        val solidColor = rawColor?.let {
            ColorUtils.ensureReadableOnSurface(it, glass.isDark)
        }
        Text(
            text = displayName,
            style = style,
            color = solidColor ?: scheme.onSurface,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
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
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    val label = when {
        growthLevel != null && !growthName.isNullOrBlank() ->
            stringResource(R.string.profile_level_format, growthLevel, growthName)
        !growthName.isNullOrBlank() -> growthName
        else -> "Lv. $growthLevel"
    }

    val shimmerProgress = if (glass.profileEffectsEnabled && !glass.reducedAnimations) {
        val transition = rememberInfiniteTransition(label = "growthShimmer")
        val x by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = SeusMotion.PERK_SHIMMER_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "growthShimmerX"
        )
        x
    } else {
        -2f
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .drawWithContent {
                    drawContent()
                    if (shimmerProgress > -1f) {
                        val band = size.width * 0.55f
                        val startX = size.width * shimmerProgress - band
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.45f),
                                    Color.Transparent
                                ),
                                start = Offset(startX, 0f),
                                end = Offset(startX + band, size.height)
                            )
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (!growthBadgePngUrl.isNullOrBlank() && allowNetworkImages) {
                AsyncImage(
                    model = growthBadgePngUrl,
                    contentDescription = growthName,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MilitaryTech,
                    contentDescription = null,
                    tint = Color(0xFFEAB308),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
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
                            color = scheme.onSurface,
                            fontFeatureSettings = "tnum"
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
