package kg.fs.veylo.rss.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kg.fs.veylo.rss.domain.GlassIntensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Atmospheric refractive ambient mesh backdrop behind the UI so iOS 26 Liquid Glass
 * surfaces visibly catch light, color depth, and specular contrast.
 * Safely deduplicates via [LocalHasLiquidBackdrop].
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val alreadyProvided = LocalHasLiquidBackdrop.current
    if (alreadyProvided) {
        Box(modifier = modifier.fillMaxSize(), content = content)
        return
    }

    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    val animateOrbs = glass.enabled && !glass.reducedAnimations && !glass.performanceMode
    val phase = if (animateOrbs) {
        val transition = rememberInfiniteTransition(label = "liquidGlassAmbient")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambientPhase"
        )
        value
    } else {
        0.7f
    }

    val intensityFactor = when {
        !glass.enabled -> 0f
        glass.intensity == GlassIntensity.LOW -> 0.55f
        glass.intensity == GlassIntensity.MEDIUM -> 0.85f
        else -> 1.15f
    }

    val orbBlurRadius = if (
        glass.enabled &&
        !glass.performanceMode &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        when (glass.intensity) {
            GlassIntensity.LOW -> 52.dp
            GlassIntensity.MEDIUM -> 72.dp
            GlassIntensity.HIGH -> 92.dp
        }
    } else {
        0.dp
    }

    CompositionLocalProvider(LocalHasLiquidBackdrop provides true) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(scheme.background)
        ) {
            if (glass.enabled && intensityFactor > 0f) {
                val baseBoost = when {
                    glass.isAmoled -> 0.45f
                    glass.isDark -> 0.95f
                    else -> 0.85f
                } * intensityFactor

                val skyColor = if (glass.isDark) SeusPalette.GlassSky else Color(0xFF60A5FA)
                val indigoColor = if (glass.isDark) SeusPalette.GlassIndigo else Color(0xFF818CF8)
                val mintColor = if (glass.isDark) SeusPalette.GlassMint else Color(0xFF34D399)
                val roseColor = if (glass.isDark) SeusPalette.GlassRose else Color(0xFFF472B6)

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (orbBlurRadius > 0.dp) Modifier.blur(orbBlurRadius) else Modifier)
                ) {
                    val w = size.width
                    val h = size.height
                    val minDim = size.minDimension

                    val dx1 = cos(phase) * w * 0.08f
                    val dy1 = sin(phase) * h * 0.06f
                    val center1 = Offset(w * 0.18f + dx1, h * 0.16f + dy1)
                    val radius1 = minDim * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                skyColor.copy(alpha = (0.34f * baseBoost).coerceAtMost(0.55f)),
                                skyColor.copy(alpha = (0.14f * baseBoost).coerceAtMost(0.28f)),
                                Color.Transparent
                            ),
                            center = center1,
                            radius = radius1
                        ),
                        radius = radius1,
                        center = center1
                    )

                    val dx2 = sin(phase * 0.85f) * w * 0.09f
                    val dy2 = cos(phase * 0.85f) * h * 0.07f
                    val center2 = Offset(w * 0.86f + dx2, h * 0.34f + dy2)
                    val radius2 = minDim * 0.68f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                indigoColor.copy(alpha = (0.30f * baseBoost).coerceAtMost(0.50f)),
                                indigoColor.copy(alpha = (0.12f * baseBoost).coerceAtMost(0.24f)),
                                Color.Transparent
                            ),
                            center = center2,
                            radius = radius2
                        ),
                        radius = radius2,
                        center = center2
                    )

                    val dx3 = cos(phase * 1.15f + 1.2f) * w * 0.07f
                    val dy3 = sin(phase * 1.15f + 1.2f) * h * 0.06f
                    val center3 = Offset(w * 0.24f + dx3, h * 0.74f + dy3)
                    val radius3 = minDim * 0.65f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                mintColor.copy(alpha = (0.24f * baseBoost).coerceAtMost(0.42f)),
                                mintColor.copy(alpha = (0.09f * baseBoost).coerceAtMost(0.18f)),
                                Color.Transparent
                            ),
                            center = center3,
                            radius = radius3
                        ),
                        radius = radius3,
                        center = center3
                    )

                    val dx4 = sin(phase + 2.4f) * w * 0.06f
                    val dy4 = cos(phase + 2.4f) * h * 0.05f
                    val center4 = Offset(w * 0.80f + dx4, h * 0.84f + dy4)
                    val radius4 = minDim * 0.58f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                roseColor.copy(alpha = (0.20f * baseBoost).coerceAtMost(0.36f)),
                                roseColor.copy(alpha = (0.07f * baseBoost).coerceAtMost(0.16f)),
                                Color.Transparent
                            ),
                            center = center4,
                            radius = radius4
                        ),
                        radius = radius4,
                        center = center4
                    )
                }
            }

            content()
        }
    }
}

/**
 * Multi-layer iOS 26 Liquid Glass optical surface modifier:
 * translucent frosted fill, convex specular reflection sheen, top-edge optical gleam,
 * diagonal prismatic rim border, and soft outer ambient shadow.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    tintOverride: Color? = null,
    isSelected: Boolean = false,
    borderWidth: Dp? = null
): Modifier = composed {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    if (!glass.enabled) {
        val solidColor = tintOverride ?: if (elevated) scheme.surfaceContainerHigh else scheme.surfaceContainer
        return@composed this
            .clip(shape)
            .background(solidColor, shape)
            .border(BorderStroke(1.dp, scheme.outlineVariant), shape)
    }

    val topAlpha: Float
    val bottomAlpha: Float
    when {
        glass.isAmoled -> when (glass.intensity) {
            GlassIntensity.LOW -> { topAlpha = 0.78f; bottomAlpha = 0.66f }
            GlassIntensity.MEDIUM -> { topAlpha = 0.58f; bottomAlpha = 0.42f }
            GlassIntensity.HIGH -> { topAlpha = 0.42f; bottomAlpha = 0.24f }
        }
        glass.isDark -> when (glass.intensity) {
            GlassIntensity.LOW -> { topAlpha = 0.74f; bottomAlpha = 0.60f }
            GlassIntensity.MEDIUM -> { topAlpha = 0.52f; bottomAlpha = 0.36f }
            GlassIntensity.HIGH -> { topAlpha = 0.36f; bottomAlpha = 0.19f }
        }
        else -> when (glass.intensity) {
            GlassIntensity.LOW -> { topAlpha = 0.76f; bottomAlpha = 0.62f }
            GlassIntensity.MEDIUM -> { topAlpha = 0.56f; bottomAlpha = 0.38f }
            GlassIntensity.HIGH -> { topAlpha = 0.38f; bottomAlpha = 0.20f }
        }
    }

    val boost = (if (elevated) 0.10f else 0f) + (if (isSelected) 0.14f else 0f)
    val startAlpha = (topAlpha + boost).coerceIn(0.18f, 0.90f)
    val endAlpha = (bottomAlpha + boost * 0.7f).coerceIn(0.12f, 0.85f)

    val baseFill = tintOverride ?: when {
        glass.isDark -> if (elevated) Color(0xFF1E293B) else Color(0xFF141B29)
        else -> if (elevated) Color(0xFFFFFFFF) else Color(0xFFFDFEFF)
    }

    val animatedStartColor by animateColorAsState(
        targetValue = baseFill.copy(alpha = startAlpha),
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 180),
        label = "liquidGlassTop"
    )
    val animatedEndColor by animateColorAsState(
        targetValue = baseFill.copy(alpha = endAlpha),
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 180),
        label = "liquidGlassBottom"
    )

    val sheenPeakAlpha = when {
        glass.isDark -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.10f
            GlassIntensity.MEDIUM -> 0.16f
            GlassIntensity.HIGH -> 0.22f
        } + (if (elevated || isSelected) 0.06f else 0f)
        else -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.38f
            GlassIntensity.MEDIUM -> 0.52f
            GlassIntensity.HIGH -> 0.68f
        } + (if (elevated || isSelected) 0.08f else 0f)
    }

    val rimStrongAlpha = when {
        glass.isDark -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.28f
            GlassIntensity.MEDIUM -> 0.44f
            GlassIntensity.HIGH -> 0.62f
        } + (if (isSelected) 0.15f else 0f)
        else -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.70f
            GlassIntensity.MEDIUM -> 0.86f
            GlassIntensity.HIGH -> 0.98f
        }
    }

    val rimPrismaticAlpha = when (glass.intensity) {
        GlassIntensity.LOW -> 0.18f
        GlassIntensity.MEDIUM -> 0.32f
        GlassIntensity.HIGH -> 0.48f
    }

    val rimSoftAlpha = if (glass.isDark) rimStrongAlpha * 0.28f else rimStrongAlpha * 0.45f

    val effectiveBorderWidth = borderWidth ?: when {
        isSelected -> 1.6.dp
        elevated -> 1.4.dp
        glass.intensity == GlassIntensity.HIGH -> 1.35.dp
        else -> 1.1.dp
    }

    val elevationDp = when {
        elevated && glass.intensity == GlassIntensity.HIGH -> 14.dp
        elevated -> 10.dp
        glass.intensity == GlassIntensity.HIGH -> 6.dp
        else -> 2.dp
    }

    val shadowColor = if (glass.isDark) {
        Color.Black.copy(alpha = 0.50f)
    } else {
        SeusPalette.GlassIndigo.copy(alpha = 0.16f)
    }

    val prismaticColors = if (isSelected) {
        listOf(
            Color.White.copy(alpha = rimStrongAlpha.coerceAtMost(1f)),
            SeusPalette.GlassSky.copy(alpha = (rimPrismaticAlpha + 0.18f).coerceAtMost(0.85f)),
            SeusPalette.GlassIris.copy(alpha = rimPrismaticAlpha),
            Color.White.copy(alpha = (rimSoftAlpha + 0.12f).coerceAtMost(0.8f))
        )
    } else {
        listOf(
            Color.White.copy(alpha = rimStrongAlpha.coerceAtMost(1f)),
            SeusPalette.GlassSky.copy(alpha = rimPrismaticAlpha),
            if (glass.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFCBD5E1).copy(alpha = 0.45f),
            SeusPalette.GlassIris.copy(alpha = rimPrismaticAlpha * 0.75f),
            Color.White.copy(alpha = rimSoftAlpha.coerceAtMost(0.75f))
        )
    }

    val topGleamAlpha = if (glass.isDark) {
        when (glass.intensity) {
            GlassIntensity.LOW -> 0.16f
            GlassIntensity.MEDIUM -> 0.28f
            GlassIntensity.HIGH -> 0.40f
        }
    } else {
        when (glass.intensity) {
            GlassIntensity.LOW -> 0.45f
            GlassIntensity.MEDIUM -> 0.65f
            GlassIntensity.HIGH -> 0.85f
        }
    }

    this
        .shadow(
            elevation = elevationDp,
            shape = shape,
            clip = false,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(animatedStartColor, animatedEndColor)
            ),
            shape = shape
        )
        .drawBehind {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheenPeakAlpha.coerceAtMost(0.85f)),
                        Color.White.copy(alpha = sheenPeakAlpha * 0.22f),
                        Color.Transparent,
                        SeusPalette.GlassSky.copy(
                            alpha = if (glass.isDark) 0.07f else 0.08f
                        )
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        }
        .drawWithContent {
            drawContent()
            val gleamH = 1.5.dp.toPx()
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = topGleamAlpha),
                        Color.White.copy(alpha = (topGleamAlpha * 0.9f)),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(0f, 0.5.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width, gleamH)
            )
        }
        .border(
            border = BorderStroke(
                width = effectiveBorderWidth,
                brush = Brush.linearGradient(colors = prismaticColors)
            ),
            shape = shape
        )
}

/**
 * Minimalist editorial Liquid Glass surface with translucent frosted optics and prismatic rim.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .liquidGlass(shape = shape, elevated = elevated)
            .padding(contentPadding),
        propagateMinConstraints = true,
        content = content
    )
}

/**
 * Clickable Liquid Glass pill / chip surface with tactile press compression and crystal selection state.
 */
@Composable
fun GlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(999.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !glass.reducedAnimations) 0.96f else 1f,
        animationSpec = tween(durationMillis = SeusMotion.DURATION_FAST, easing = SeusMotion.EaseOutExpo),
        label = "glassPillScale"
    )

    val tintOverride = when {
        selected && glass.enabled -> if (glass.isDark) {
            Color(0xFF334155)
        } else {
            Color(0xFFFFFFFF)
        }
        selected && !glass.enabled -> scheme.onSurface
        else -> null
    }
    val contentColor = when {
        selected && !glass.enabled -> scheme.background
        selected -> scheme.onSurface
        else -> scheme.onSurface
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(
                shape = shape,
                elevated = selected,
                tintOverride = tintOverride,
                isSelected = selected
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Circular / squircle Liquid Glass icon well for top app bars and floating actions.
 */
@Composable
fun GlassIconWell(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassConfig.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !glass.reducedAnimations) 0.94f else 1f,
        animationSpec = tween(durationMillis = SeusMotion.DURATION_FAST, easing = SeusMotion.EaseOutExpo),
        label = "glassIconWellScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(shape = shape, elevated = false)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * iOS 26 Floating Liquid Glass Top App Bar capsule (or full-width solid bar when glass is disabled).
 */
@Composable
fun GlassTopAppBar(
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    if (glass.enabled) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        elevated = true
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    title()
                }
                actions()
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(scheme.background)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    title()
                }
                actions()
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = scheme.outlineVariant
            )
        }
    }
}

/**
 * iOS 26 Liquid Glass modal dialog with frosted optical surface and prismatic border.
 */
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassSurface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            elevated = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                            icon()
                        }
                    }
                }
                ProvideTextStyle(
                    value = MaterialTheme.typography.titleLarge.copy(color = scheme.onSurface)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        title()
                    }
                }
                ProvideTextStyle(
                    value = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        text()
                    }
                }
                Spacer(Modifier.height(2.dp))
                if (dismissButton != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dismissButton()
                        Spacer(Modifier.width(8.dp))
                        confirmButton()
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        confirmButton()
                    }
                }
            }
        }
    }
}
