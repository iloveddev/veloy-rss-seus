package kg.fs.veylo.rss.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.domain.GlassIntensity

/**
 * Reusable Material You 3 + Glassmorphism surface.
 *
 * Applies real RenderEffect backdrop blur on an isolated background layer when supported and
 * enabled (never blurring foreground text/icons), layered with theme-aware translucent tint,
 * subtle specular highlight gradient, thin luminous border, and graceful fallback when disabled
 * or in Performance Mode.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    val tintAlpha = when {
        !glass.enabled -> 0.98f
        glass.isAmoled -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.88f
            GlassIntensity.MEDIUM -> 0.78f
            GlassIntensity.HIGH -> 0.68f
        }
        glass.isDark -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.86f
            GlassIntensity.MEDIUM -> 0.74f
            GlassIntensity.HIGH -> 0.62f
        }
        else -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.90f
            GlassIntensity.MEDIUM -> 0.80f
            GlassIntensity.HIGH -> 0.70f
        }
    }

    val baseTint = if (elevated) scheme.surfaceContainerHigh else scheme.surfaceContainer
    val animatedTint by animateColorAsState(
        targetValue = baseTint.copy(alpha = tintAlpha),
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 220),
        label = "glassTint"
    )

    val borderColor = if (glass.enabled) {
        if (glass.isDark) {
            Color.White.copy(
                alpha = when (glass.intensity) {
                    GlassIntensity.LOW -> 0.08f
                    GlassIntensity.MEDIUM -> 0.14f
                    GlassIntensity.HIGH -> 0.20f
                }
            )
        } else {
            Color.White.copy(
                alpha = when (glass.intensity) {
                    GlassIntensity.LOW -> 0.45f
                    GlassIntensity.MEDIUM -> 0.65f
                    GlassIntensity.HIGH -> 0.85f
                }
            )
        }
    } else {
        scheme.outlineVariant.copy(alpha = 0.55f)
    }

    val highlightBrush = if (glass.enabled) {
        Brush.verticalGradient(
            colors = listOf(
                if (glass.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.38f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val blurRadius: Dp = if (
        glass.enabled &&
        !glass.performanceMode &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        when (glass.intensity) {
            GlassIntensity.LOW -> 8.dp
            GlassIntensity.MEDIUM -> 16.dp
            GlassIntensity.HIGH -> 24.dp
        }
    } else {
        0.dp
    }

    val shadowElevation = if (elevated && glass.enabled && !glass.performanceMode) 10.dp else 2.dp

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = scheme.primary.copy(alpha = 0.12f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(shape)
    ) {
        // Isolated atmospheric backdrop layer — only this layer blurs, keeping foreground sharp
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
                .background(animatedTint)
                .background(highlightBrush)
        )

        // Foreground content + crisp translucent edge
        Box(
            modifier = Modifier
                .border(BorderStroke(0.8.dp, borderColor), shape)
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassTopAppBar(
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    val barModifier = modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp)

    if (glass.enabled) {
        GlassSurface(
            modifier = barModifier,
            shape = RoundedCornerShape(24.dp),
            elevated = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp),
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
        Surface(
            modifier = barModifier,
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceContainerHigh,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp),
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
    }
}
