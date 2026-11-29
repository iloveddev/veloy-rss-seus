package kg.fs.veylo.rss.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kg.fs.veylo.rss.domain.GlassIntensity
import kg.fs.veylo.rss.domain.TextSizePreset
import kg.fs.veylo.rss.domain.ThemeMode
import kg.fs.veylo.rss.domain.UserSettings

data class GlassRuntimeConfig(
    val enabled: Boolean = true,
    val intensity: GlassIntensity = GlassIntensity.MEDIUM,
    val isDark: Boolean = false,
    val isAmoled: Boolean = false,
    val performanceMode: Boolean = false,
    val reducedAnimations: Boolean = false,
    val profileEffectsEnabled: Boolean = true
)

val LocalGlassConfig = staticCompositionLocalOf { GlassRuntimeConfig() }

object SeusPalette {
    val LinkBlue = Color(0xFF3B82F6)
    val SuccessLight = Color(0xFF09825D)
    val SuccessDark = Color(0xFF3FB950)
    val WarningLight = Color(0xFF983705)
    val WarningDark = Color(0xFFD29922)
    val UnreadTintLight = Color(0xFFFFF6DC)
    val UnreadTintDark = Color(0xFF2B2413)
    val HoverLight = Color(0xFFEEF1F5)
    val HoverDark = Color(0xFF1F2630)
}

private val LightFallbackColors = lightColorScheme(
    primary = Color(0xFF24292F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0F3F5),
    onPrimaryContainer = Color(0xFF1A1F36),
    secondary = Color(0xFF4F566B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF0F3F5),
    onSecondaryContainer = Color(0xFF1A1F36),
    tertiary = Color(0xFF3B82F6),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEFF6FF),
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A1F36),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1F36),
    surfaceVariant = Color(0xFFF0F3F5),
    onSurfaceVariant = Color(0xFF697386),
    surfaceContainerLowest = Color(0xFFFCFCFC),
    surfaceContainerLow = Color(0xFFF6F8FA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F3F5),
    surfaceContainerHighest = Color(0xFFEEF1F5),
    outline = Color(0xFFD0D7DE),
    outlineVariant = Color(0xFFE3E8EE),
    error = Color(0xFFCD3D64),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkFallbackColors = darkColorScheme(
    primary = Color(0xFFE6EDF3),
    onPrimary = Color(0xFF161B22),
    primaryContainer = Color(0xFF21262D),
    onPrimaryContainer = Color(0xFFE6EDF3),
    secondary = Color(0xFFC9D1D9),
    onSecondary = Color(0xFF161B22),
    secondaryContainer = Color(0xFF21262D),
    onSecondaryContainer = Color(0xFFE6EDF3),
    tertiary = Color(0xFF3B82F6),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF1C2536),
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = Color(0xFF1A1A1A),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF1A1A1A),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF21262D),
    onSurfaceVariant = Color(0xFF9198A1),
    surfaceContainerLowest = Color(0xFF010409),
    surfaceContainerLow = Color(0xFF161B22),
    surfaceContainer = Color(0xFF1C2128),
    surfaceContainerHigh = Color(0xFF21262D),
    surfaceContainerHighest = Color(0xFF282D33),
    outline = Color(0xFF3D444D),
    outlineVariant = Color(0xFF30363D),
    error = Color(0xFFF85149),
    onError = Color(0xFF260909),
    errorContainer = Color(0xFF2B1418),
    onErrorContainer = Color(0xFFFCA5A5)
)

private fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A0D),
    surfaceContainer = Color(0xFF0D1015),
    surfaceContainerHigh = Color(0xFF161B22),
    surfaceContainerHighest = Color(0xFF1F2630),
    outlineVariant = Color(0xFF21262D)
)

private val RssIdeShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

private fun scaledTypography(preset: TextSizePreset): Typography {
    val s = preset.scaleMultiplier
    val ff = FontFamily.SansSerif
    return Typography(
        headlineMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * s).sp,
            lineHeight = (30f * s).sp,
            letterSpacing = (-0.4).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Bold,
            fontSize = (20f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        titleLarge = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * s).sp,
            lineHeight = (24f * s).sp,
            letterSpacing = (-0.2).sp
        ),
        titleMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15.5f * s).sp,
            lineHeight = (21f * s).sp,
            letterSpacing = (-0.1).sp
        ),
        titleSmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
            lineHeight = (19f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (22f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * s).sp,
            lineHeight = (19.5f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Normal,
            fontSize = (12.5f * s).sp,
            lineHeight = (17f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * s).sp,
            lineHeight = (17f * s).sp
        ),
        labelMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp
        ),
        labelSmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp
        )
    )
}

@Composable
fun RssIdeTheme(
    settings: UserSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val baseScheme = if (settings.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (useDark) DarkFallbackColors else LightFallbackColors
    }

    val finalScheme = if (isAmoled) baseScheme.toAmoledScheme() else baseScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    val glassConfig = GlassRuntimeConfig(
        enabled = settings.glassEnabled,
        intensity = settings.glassIntensity,
        isDark = useDark,
        isAmoled = isAmoled,
        performanceMode = settings.performanceMode,
        reducedAnimations = settings.reducedAnimations || settings.performanceMode,
        profileEffectsEnabled = settings.profileEffectsEnabled && !settings.performanceMode
    )

    CompositionLocalProvider(LocalGlassConfig provides glassConfig) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = scaledTypography(settings.textSizePreset),
            shapes = RssIdeShapes,
            content = content
        )
    }
}
