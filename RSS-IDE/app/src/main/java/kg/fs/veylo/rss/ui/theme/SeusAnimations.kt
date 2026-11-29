package kg.fs.veylo.rss.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Motion curve & timing tokens faithfully ported from S.EUS web stylesheets:
 *   --ease-out-expo: cubic-bezier(.16, 1, .3, 1)
 *   --duration-fast: 150ms / normal: 200ms / slow: 300ms / long: 500ms
 *   progress-slide: 1100ms cubic-bezier(.4, 0, .2, 1)
 */
object SeusMotion {
    val EaseOutExpo: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val ProgressEasing: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    const val DURATION_FAST = 150
    const val DURATION_NORMAL = 200
    const val DURATION_SLOW = 300
    const val DURATION_LONG = 500
    const val PROGRESS_SLIDE_MS = 1100
    const val PERK_SHIMMER_MS = 2600
    const val AVATAR_COMET_MS = 3500
    const val SKELETON_SHIMMER_MS = 1400
}

/**
 * Exact Compose port of S.EUS `.progress-slide` top activity bar (`2dp` track + 1/3 sliding pill).
 */
@Composable
fun SeusTopProgressBar(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassConfig.current
    val scheme = MaterialTheme.colorScheme

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(SeusMotion.DURATION_FAST)) + expandVertically(),
        exit = fadeOut(tween(SeusMotion.DURATION_FAST)) + shrinkVertically()
    ) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(scheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            val totalWidth = maxWidth
            val pillWidth = totalWidth / 3f

            val progress = if (glass.reducedAnimations) {
                0.33f
            } else {
                val transition = rememberInfiniteTransition(label = "seusProgressSlide")
                val value by transition.animateFloat(
                    initialValue = -0.35f,
                    targetValue = 1.05f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = SeusMotion.PROGRESS_SLIDE_MS,
                            easing = SeusMotion.ProgressEasing
                        ),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "seusProgressOffset"
                )
                value
            }

            Box(
                modifier = Modifier
                    .offset(x = totalWidth * progress)
                    .width(pillWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.onSurface)
            )
        }
    }
}

/**
 * S.EUS `@keyframes slide-up`: opacity 0->1 + translateY(8dp -> 0) over 300ms EaseOutExpo.
 */
fun Modifier.seusSlideUpEntrance(
    key: Any? = Unit,
    delayMillis: Int = 0
): Modifier = composed {
    val glass = LocalGlassConfig.current
    if (glass.reducedAnimations) return@composed this

    val progress = remember(key) { Animatable(0f) }
    val distancePx = with(LocalDensity.current) { 10.dp.toPx() }

    LaunchedEffect(key) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SeusMotion.DURATION_SLOW,
                easing = SeusMotion.EaseOutExpo
            )
        )
    }

    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * distancePx
    }
}

/**
 * S.EUS `@keyframes pop-in`: opacity 0->1, scale 0.96->1, translateY(6dp -> 0) over 300ms EaseOutExpo.
 */
fun Modifier.seusPopInEntrance(
    key: Any? = Unit
): Modifier = composed {
    val glass = LocalGlassConfig.current
    if (glass.reducedAnimations) return@composed this

    val progress = remember(key) { Animatable(0f) }
    val distancePx = with(LocalDensity.current) { 6.dp.toPx() }

    LaunchedEffect(key) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SeusMotion.DURATION_SLOW,
                easing = SeusMotion.EaseOutExpo
            )
        )
    }

    val scaleVal = 0.96f + 0.04f * progress.value
    graphicsLayer {
        alpha = progress.value
        scaleX = scaleVal
        scaleY = scaleVal
        translationY = (1f - progress.value) * distancePx
    }
}

/**
 * Tactile S.EUS press feedback (active subtle compress without bouncy Material ripple slop).
 */
fun Modifier.seusPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.985f
): Modifier = composed {
    val glass = LocalGlassConfig.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !glass.reducedAnimations) pressedScale else 1f,
        animationSpec = tween(durationMillis = SeusMotion.DURATION_FAST, easing = SeusMotion.EaseOutExpo),
        label = "seusPressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
