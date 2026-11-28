package kg.fs.veylo.rss.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.domain.GlassIntensity

/**
 * Minimalist editorial surface with crisp 1dp hairline border and optional translucent backdrop.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    val tintAlpha = when {
        !glass.enabled -> 1f
        glass.isAmoled -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.96f
            GlassIntensity.MEDIUM -> 0.90f
            GlassIntensity.HIGH -> 0.82f
        }
        glass.isDark -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.97f
            GlassIntensity.MEDIUM -> 0.92f
            GlassIntensity.HIGH -> 0.85f
        }
        else -> when (glass.intensity) {
            GlassIntensity.LOW -> 0.98f
            GlassIntensity.MEDIUM -> 0.94f
            GlassIntensity.HIGH -> 0.88f
        }
    }

    val baseTint = if (elevated) scheme.surfaceContainerHigh else scheme.surfaceContainer
    val animatedTint by animateColorAsState(
        targetValue = baseTint.copy(alpha = tintAlpha),
        animationSpec = tween(durationMillis = if (glass.reducedAnimations) 0 else 180),
        label = "glassTint"
    )

    val borderColor = if (glass.isDark) {
        scheme.outlineVariant.copy(
            alpha = when {
                !glass.enabled -> 0.95f
                glass.intensity == GlassIntensity.HIGH -> 0.9f
                else -> 0.85f
            }
        )
    } else {
        scheme.outlineVariant
    }

    val blurRadius: Dp = if (
        glass.enabled &&
        !glass.performanceMode &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        when (glass.intensity) {
            GlassIntensity.LOW -> 4.dp
            GlassIntensity.MEDIUM -> 8.dp
            GlassIntensity.HIGH -> 14.dp
        }
    } else {
        0.dp
    }

    Box(
        modifier = modifier.clip(shape)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
                .background(animatedTint)
        )

        Box(
            modifier = Modifier
                .border(BorderStroke(1.dp, borderColor), shape)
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

    val barColor = if (glass.enabled) {
        scheme.background.copy(alpha = if (glass.isDark) 0.90f else 0.94f)
    } else {
        scheme.background
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barColor)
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
