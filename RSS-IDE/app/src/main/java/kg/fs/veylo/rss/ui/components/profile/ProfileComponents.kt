package kg.fs.veylo.rss.ui.components.profile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val effectColor = if (glass.profileEffectsEnabled) {
        ColorUtils.parseSafeHexColor(avatarEffect?.color)
    } else {
        null
    }

    val ringWidth = if (effectColor != null) 3.dp else 1.5.dp
    val showAnimatedRing = effectColor != null &&
        glass.profileEffectsEnabled &&
        !glass.reducedAnimations &&
        avatarEffect?.style.equals("marquee", ignoreCase = true)

    val rotationAngle = if (showAnimatedRing) {
        val transition = rememberInfiniteTransition(label = "avatarAurora")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraAngle"
        )
        angle
    } else {
        0f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (effectColor != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(rotationAngle)
                    .border(
                        width = ringWidth,
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                effectColor,
                                scheme.tertiary,
                                effectColor.copy(alpha = 0.45f),
                                effectColor
                            )
                        ),
                        shape = CircleShape
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
            )
        }

        val innerSize = size - (ringWidth * 2 + 2.dp)
        val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onPrimaryContainer,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReputationAndBadgesRow(
    growthLevel: Int?,
    growthName: String?,
    growthBadgePngUrl: String?,
    staff: Boolean,
    badges: List<ProfileBadge>,
    allowNetworkImages: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    if (growthLevel == null && growthName == null && !staff && badges.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (staff) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = scheme.tertiaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.profile_staff_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onTertiaryContainer
                    )
                }
            }
        }

        if (growthLevel != null || !growthName.isNullOrBlank()) {
            val label = when {
                growthLevel != null && !growthName.isNullOrBlank() ->
                    stringResource(R.string.profile_level_format, growthLevel, growthName)
                !growthName.isNullOrBlank() -> growthName
                else -> "Lv. $growthLevel"
            }
            AssistChip(
                onClick = {},
                enabled = false,
                leadingIcon = {
                    if (!growthBadgePngUrl.isNullOrBlank() && allowNetworkImages) {
                        AsyncImage(
                            model = growthBadgePngUrl,
                            contentDescription = growthName,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MilitaryTech,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }

        badges.forEach { badge ->
            val label = if (!badge.text.isNullOrBlank()) {
                "${badge.name} · ${badge.text}"
            } else {
                badge.name
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = scheme.secondaryContainer
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun StatsGlassCard(
    title: String,
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                items.forEach { (label, value) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
