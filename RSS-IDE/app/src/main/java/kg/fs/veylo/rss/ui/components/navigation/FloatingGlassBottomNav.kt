package kg.fs.veylo.rss.ui.components.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.ui.theme.LocalGlassConfig
import kg.fs.veylo.rss.ui.theme.SeusMotion
import kg.fs.veylo.rss.ui.theme.liquidGlass

enum class PrimaryDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("feed", R.string.nav_feed, Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("explore", R.string.nav_explore, Icons.Rounded.Explore, Icons.Outlined.Explore),
    FOLLOWING("following", R.string.nav_following, Icons.Rounded.RssFeed, Icons.Outlined.RssFeed),
    PROFILE("profile", R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
}

@Stable
class BottomNavScrollState(
    private val thresholdPx: Float = 28f
) {
    var isVisible by mutableStateOf(true)
        private set

    private var accumulatedDelta by mutableFloatStateOf(0f)

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (dy < 0f) {
                accumulatedDelta = if (accumulatedDelta < 0f) accumulatedDelta + dy else dy
                if (accumulatedDelta <= -thresholdPx) {
                    isVisible = false
                    accumulatedDelta = 0f
                }
            } else if (dy > 0f) {
                accumulatedDelta = if (accumulatedDelta > 0f) accumulatedDelta + dy else dy
                if (accumulatedDelta >= thresholdPx) {
                    isVisible = true
                    accumulatedDelta = 0f
                }
            }
            return Offset.Zero
        }
    }

    fun show() {
        isVisible = true
        accumulatedDelta = 0f
    }
}

@Composable
fun rememberBottomNavScrollState(): BottomNavScrollState = remember { BottomNavScrollState() }

@Composable
fun FloatingGlassBottomNav(
    selectedDestination: PrimaryDestination,
    visible: Boolean,
    onSelect: (PrimaryDestination) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true
) {
    val glass = LocalGlassConfig.current
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val transitionDuration = if (glass.reducedAnimations) 0 else SeusMotion.DURATION_SLOW

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxWidth(),
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = transitionDuration, easing = SeusMotion.EaseOutExpo)
        ) + fadeIn(tween(durationMillis = transitionDuration)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = transitionDuration, easing = SeusMotion.EaseOutExpo)
        ) + fadeOut(tween(durationMillis = transitionDuration))
    ) {
        val destinations = PrimaryDestination.entries
        val selectedIndex = destinations.indexOf(selectedDestination).coerceAtLeast(0)

        if (glass.enabled) {
            // iOS 26 Floating Liquid Glass Capsule Dock + sliding refractive glass lens
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                scheme.background.copy(alpha = if (glass.isDark) 0.42f else 0.34f)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(32.dp),
                            elevated = true
                        )
                        .padding(horizontal = 5.dp, vertical = 5.dp)
                ) {
                    val itemWidth = maxWidth / destinations.size
                    val lensOffset by animateDpAsState(
                        targetValue = itemWidth * selectedIndex,
                        animationSpec = if (glass.reducedAnimations) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        },
                        label = "liquidGlassLensOffset"
                    )

                    val lensTint = if (glass.isDark) {
                        Color(0xFF334155)
                    } else {
                        Color(0xFFFFFFFF)
                    }

                    // Sliding Liquid Glass Lens Pill behind active tab
                    Box(
                        modifier = Modifier
                            .offset(x = lensOffset)
                            .width(itemWidth)
                            .fillMaxHeight()
                            .liquidGlass(
                                shape = RoundedCornerShape(27.dp),
                                elevated = true,
                                tintOverride = lensTint,
                                isSelected = true
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val isSelected = dest == selectedDestination
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    scheme.onSurface
                                } else {
                                    scheme.onSurface.copy(alpha = if (glass.isDark) 0.68f else 0.62f)
                                },
                                label = "navItemColor"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (isSelected && !glass.reducedAnimations) 1.08f else 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "navIconScale"
                            )
                            val label = stringResource(dest.labelRes)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics { selected = isSelected }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        if (!isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(dest)
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Solid fallback when glass is disabled in Settings
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLowest)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = scheme.outlineVariant
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                ) {
                    val itemWidth = maxWidth / destinations.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = itemWidth * selectedIndex,
                        animationSpec = tween(
                            durationMillis = if (glass.reducedAnimations) 0 else SeusMotion.DURATION_SLOW,
                            easing = SeusMotion.EaseOutExpo
                        ),
                        label = "navUnderlineOffset"
                    )

                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(itemWidth)
                            .height(2.dp)
                            .padding(horizontal = 20.dp)
                            .background(scheme.onSurface)
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val isSelected = dest == selectedDestination
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant,
                                label = "navItemColor"
                            )
                            val label = stringResource(dest.labelRes)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics { selected = isSelected }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        if (!isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(dest)
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
