package kg.fs.veylo.rss.update.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig

@Immutable
data class VeyloUpdateColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val border: Color,
    val borderStrong: Color,
    val foreground: Color,
    val mutedForeground: Color,
    val primaryBg: Color,
    val primaryFg: Color,
    val success: Color,
    val successBg: Color,
    val warning: Color,
    val warningBg: Color,
    val danger: Color,
    val dangerBg: Color
)

@Composable
fun rememberVeyloUpdateColors(): VeyloUpdateColors {
    val glass = LocalGlassConfig.current
    return remember(glass.isDark, glass.isAmoled, glass.enabled) {
        if (glass.isDark) {
            val bg = if (glass.isAmoled) Color(0xFF000000) else Color(0xFF09090B)
            val surf = when {
                glass.isAmoled && glass.enabled -> Color(0xE60B0B0E)
                glass.isAmoled -> Color(0xFF0A0A0C)
                glass.enabled -> Color(0xEB111114)
                else -> Color(0xFF111113)
            }
            VeyloUpdateColors(
                background = bg,
                surface = surf,
                surfaceElevated = Color(0xFF18181B),
                surfaceMuted = Color(0xFF141417),
                border = Color(0xFF27272A),
                borderStrong = Color(0xFF3F3F46),
                foreground = Color(0xFFFAFAFA),
                mutedForeground = Color(0xFFA1A1AA),
                primaryBg = Color(0xFFFAFAFA),
                primaryFg = Color(0xFF09090B),
                success = Color(0xFF22C55E),
                successBg = Color(0xFF0D2818),
                warning = Color(0xFFF59E0B),
                warningBg = Color(0xFF2B1F09),
                danger = Color(0xFFEF4444),
                dangerBg = Color(0xFF2A1114)
            )
        } else {
            val surf = if (glass.enabled) Color(0xF0FFFFFF) else Color(0xFFFFFFFF)
            VeyloUpdateColors(
                background = Color(0xFFFAFAFA),
                surface = surf,
                surfaceElevated = Color(0xFFF4F4F5),
                surfaceMuted = Color(0xFFF4F4F5),
                border = Color(0xFFE4E4E7),
                borderStrong = Color(0xFFD4D4D8),
                foreground = Color(0xFF09090B),
                mutedForeground = Color(0xFF71717A),
                primaryBg = Color(0xFF18181B),
                primaryFg = Color(0xFFFAFAFA),
                success = Color(0xFF15803D),
                successBg = Color(0xFFDCFCE7),
                warning = Color(0xFFB45309),
                warningBg = Color(0xFFFEF3C7),
                danger = Color(0xFFDC2626),
                dangerBg = Color(0xFFFEE2E2)
            )
        }
    }
}

/**
 * Crisp 24dp Lucide-style vector icons tailored for Veylo's Shadcn + Threads update UI.
 */
object VeyloUpdateIcons {

    private fun lucideIcon(name: String, paths: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(paths).build()
    }

    val Download: ImageVector by lazy {
        lucideIcon("LucideDownload") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 15f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(12f, 15f)
                verticalLineTo(3f)
            }
        }
    }

    val RefreshCw: ImageVector by lazy {
        lucideIcon("LucideRefreshCw") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 5.64f)
                lineTo(21f, 8f)
                moveTo(21f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(16f)
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, false, true, 5.64f, 18.36f)
                lineTo(3f, 16f)
                moveTo(8f, 16f)
                horizontalLineTo(3f)
                verticalLineTo(21f)
            }
        }
    }

    val ShieldAlert: ImageVector by lazy {
        lucideIcon("LucideShieldAlert") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 13f)
                curveTo(20f, 18f, 16.5f, 20.5f, 12.34f, 21.95f)
                curveTo(12.12f, 22.02f, 11.88f, 22.02f, 11.66f, 21.95f)
                curveTo(7.5f, 20.5f, 4f, 18f, 4f, 13f)
                verticalLineTo(6f)
                curveTo(4f, 5.45f, 4.45f, 5f, 5f, 5f)
                curveTo(7f, 5f, 9.5f, 3.8f, 11.24f, 2.28f)
                curveTo(11.68f, 1.91f, 12.32f, 1.91f, 12.76f, 2.28f)
                curveTo(14.5f, 3.8f, 17f, 5f, 19f, 5f)
                curveTo(19.55f, 5f, 20f, 5.45f, 20f, 6f)
                close()
                moveTo(12f, 8f)
                verticalLineTo(12f)
                moveTo(12f, 16f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        lucideIcon("LucideCheckCircle2") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                close()
                moveTo(9f, 12f)
                lineTo(11f, 14f)
                lineTo(15f, 10f)
            }
        }
    }

    val ArrowUpRight: ImageVector by lazy {
        lucideIcon("LucideArrowUpRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                moveTo(7f, 17f)
                lineTo(17f, 7f)
            }
        }
    }

    val History: ImageVector by lazy {
        lucideIcon("LucideHistory") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, true, false, 9f, 3.3f)
                lineTo(3f, 8f)
                moveTo(3f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(8f)
                moveTo(12f, 7f)
                verticalLineTo(12f)
                lineTo(16f, 14f)
            }
        }
    }

    val FileDown: ImageVector by lazy {
        lucideIcon("LucideFileDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(15f, 2f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 6f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(7f)
                close()
                moveTo(14f, 2f)
                verticalLineTo(8f)
                horizontalLineTo(20f)
                moveTo(12f, 18f)
                verticalLineTo(12f)
                moveTo(9f, 15f)
                lineTo(12f, 18f)
                lineTo(15f, 15f)
            }
        }
    }

    val WifiOff: ImageVector by lazy {
        lucideIcon("LucideWifiOff") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 2f)
                lineTo(22f, 22f)
                moveTo(8.5f, 16.5f)
                arcTo(5f, 5f, 0f, false, true, 15.5f, 16.5f)
                moveTo(5f, 12.86f)
                arcTo(10f, 10f, 0f, false, true, 10.17f, 10.18f)
                moveTo(12f, 20f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Close: ImageVector by lazy {
        lucideIcon("LucideX") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }
}

@Composable
fun VeyloUpdateSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = rememberVeyloUpdateColors()
    val glass = LocalGlassConfig.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgColor = if (elevated) colors.surfaceElevated else colors.surface

    val surfaceModifier = if (glass.enabled) {
        modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        bgColor,
                        bgColor.copy(alpha = if (glass.isDark) 0.92f else 0.96f)
                    )
                ),
                shape = shape
            )
            .border(BorderStroke(1.dp, colors.border), shape)
    } else {
        modifier
            .clip(shape)
            .background(bgColor, shape)
            .border(BorderStroke(1.dp, colors.border), shape)
    }

    Box(
        modifier = surfaceModifier.padding(contentPadding),
        content = content
    )
}

enum class VeyloButtonVariant {
    PRIMARY,
    OUTLINE,
    GHOST,
    DESTRUCTIVE
}

@Composable
fun VeyloUpdateButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: VeyloButtonVariant = VeyloButtonVariant.PRIMARY,
    leadingIcon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val colors = rememberVeyloUpdateColors()
    val glass = LocalGlassConfig.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !glass.reducedAnimations) 0.98f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "veyloBtnScale"
    )

    val bg = when (variant) {
        VeyloButtonVariant.PRIMARY -> colors.primaryBg
        VeyloButtonVariant.OUTLINE -> colors.surface
        VeyloButtonVariant.GHOST -> Color.Transparent
        VeyloButtonVariant.DESTRUCTIVE -> colors.danger
    }
    val fg = when (variant) {
        VeyloButtonVariant.PRIMARY -> colors.primaryFg
        VeyloButtonVariant.OUTLINE -> colors.foreground
        VeyloButtonVariant.GHOST -> colors.mutedForeground
        VeyloButtonVariant.DESTRUCTIVE -> Color.White
    }
    val border = when (variant) {
        VeyloButtonVariant.PRIMARY -> null
        VeyloButtonVariant.OUTLINE -> BorderStroke(1.dp, colors.borderStrong)
        VeyloButtonVariant.GHOST -> null
        VeyloButtonVariant.DESTRUCTIVE -> null
    }
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.52f
            }
            .clip(shape)
            .background(bg, shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = fg
            )
            Spacer(Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

enum class VeyloBadgeTone {
    NEUTRAL,
    SUCCESS,
    INFO,
    WARNING,
    DANGER
}

@Composable
fun VeyloUpdateBadge(
    text: String,
    tone: VeyloBadgeTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val colors = rememberVeyloUpdateColors()
    val (bg, fg, borderColor) = when (tone) {
        VeyloBadgeTone.NEUTRAL -> Triple(colors.surfaceMuted, colors.mutedForeground, colors.border)
        VeyloBadgeTone.SUCCESS -> Triple(colors.successBg, colors.success, colors.success.copy(alpha = 0.28f))
        VeyloBadgeTone.INFO -> Triple(colors.surfaceElevated, colors.foreground, colors.borderStrong)
        VeyloBadgeTone.WARNING -> Triple(colors.warningBg, colors.warning, colors.warning.copy(alpha = 0.30f))
        VeyloBadgeTone.DANGER -> Triple(colors.dangerBg, colors.danger, colors.danger.copy(alpha = 0.32f))
    }
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun VeyloUpdateSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = rememberVeyloUpdateColors()
    val glass = LocalGlassConfig.current

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.primaryBg else colors.surfaceMuted,
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 160),
        label = "veyloSwitchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.primaryFg else colors.mutedForeground,
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 160),
        label = "veyloSwitchThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "veyloSwitchOffset"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(trackColor)
            .border(
                BorderStroke(1.dp, if (checked) colors.primaryBg else colors.borderStrong),
                RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(thumbColor)
        )
    }
}

@Composable
fun VeyloUpdateProgressBar(
    progress: Float,
    indeterminate: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = rememberVeyloUpdateColors()
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "veyloProgress"
    )
    val shape = RoundedCornerShape(4.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .background(colors.surfaceMuted)
            .border(BorderStroke(1.dp, colors.border), shape)
    ) {
        if (indeterminate) {
            val transition = rememberInfiniteTransition(label = "indeterminateBar")
            val shift by transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1100, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "indeterminateShift"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.35f)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = shift * size.width * 2.8f
                    }
                    .background(colors.foreground, shape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .background(colors.foreground, shape)
            )
        }
    }
}
