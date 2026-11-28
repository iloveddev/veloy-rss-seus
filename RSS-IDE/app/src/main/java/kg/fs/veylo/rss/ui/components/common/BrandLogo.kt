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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun RssIdeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.26f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(scheme.primary, scheme.tertiary)
            ),
            cornerRadius = CornerRadius(corner, corner),
            size = Size(w, h)
        )

        // Subtle inner glass highlight border
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            cornerRadius = CornerRadius(corner, corner),
            size = Size(w, h),
            style = Stroke(width = w * 0.03f)
        )

        val dotRadius = w * 0.085f
        val originX = w * 0.28f
        val originY = h * 0.72f

        drawCircle(
            color = Color.White,
            radius = dotRadius,
            center = Offset(originX + dotRadius * 0.6f, originY - dotRadius * 0.6f)
        )

        val strokeWidth = w * 0.085f
        val innerRadius = w * 0.26f
        drawArc(
            color = Color.White.copy(alpha = 0.9f),
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(originX - innerRadius, originY - innerRadius),
            size = Size(innerRadius * 2f, innerRadius * 2f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val outerRadius = w * 0.45f
        drawArc(
            color = Color.White,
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
    val alpha = if (glass.reducedAnimations) {
        0.45f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val animated by transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        animated
    }

    val shimmerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)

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
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(shimmerColor)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor)
                    )
                }
            }
        }
    }
}
