package kg.fs.veylo.rss.ui.components.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusMotion
import kg.fs.veylo.rss.ui.theme.SeusPalette

@Composable
fun RssIdeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val glass = LocalGlassConfig.current
    val bgColor = if (glass.isDark) Color(0xFF14151B) else Color(0xFF09090B)
    val borderColor = if (glass.isDark) Color(0xFF2D303E) else Color(0xFF1F212A)
    val glyphColor = Color(0xFFFAFAFC)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.22f

        drawRoundRect(
            color = bgColor,
            cornerRadius = CornerRadius(corner, corner),
            size = Size(w, h)
        )

        drawRoundRect(
            color = borderColor,
            cornerRadius = CornerRadius(corner, corner),
            size = Size(w, h),
            style = Stroke(width = (w * 0.035f).coerceAtLeast(1.5f))
        )

        val dotRadius = w * 0.08f
        val originX = w * 0.29f
        val originY = h * 0.71f

        drawCircle(
            color = glyphColor,
            radius = dotRadius,
            center = Offset(originX + dotRadius * 0.55f, originY - dotRadius * 0.55f)
        )

        val strokeWidth = w * 0.08f
        val innerRadius = w * 0.25f
        drawArc(
            color = glyphColor.copy(alpha = 0.88f),
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(originX - innerRadius, originY - innerRadius),
            size = Size(innerRadius * 2f, innerRadius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val outerRadius = w * 0.43f
        drawArc(
            color = glyphColor,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(originX - outerRadius, originY - outerRadius),
            size = Size(outerRadius * 2f, outerRadius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SkeletonFeedPlaceholder(modifier: Modifier = Modifier) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme
    val baseColor = scheme.surfaceContainerLow
    val highlightColor = if (glass.isDark) SeusPalette.HoverDark else SeusPalette.HoverLight

    val shimmerBrush = if (glass.reducedAnimations) {
        Brush.linearGradient(colors = listOf(baseColor, baseColor))
    } else {
        val transition = rememberInfiniteTransition(label = "seusSkeleton")
        val shift by transition.animateFloat(
            initialValue = -400f,
            targetValue = 1200f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = SeusMotion.SKELETON_SHIMMER_MS,
                    easing = SeusMotion.ProgressEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "skeletonSweep"
        )
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(shift, 0f),
            end = Offset(shift + 380f, 180f)
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(shimmerBrush)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.42f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmerBrush)
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
        }
    }
}
