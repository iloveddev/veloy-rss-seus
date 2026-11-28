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

private val LightFallbackColors = lightColorScheme(
    primary = Color(0xFF0F5E9C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2E4FF),
    onPrimaryContainer = Color(0xFF001C38),
    secondary = Color(0xFF4C6278),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE6FF),
    onSecondaryContainer = Color(0xFF071E31),
    tertiary = Color(0xFF6B5778),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3DAFF),
    onTertiaryContainer = Color(0xFF251432),
    background = Color(0xFFF8FAFD),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8FAFD),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E6EE),
    onSurfaceVariant = Color(0xFF434952),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F5FA),
    surfaceContainer = Color(0xFFECEFF5),
    surfaceContainerHigh = Color(0xFFE6EAF1),
    surfaceContainerHighest = Color(0xFFE0E4EC),
    outline = Color(0xFF737982),
    outlineVariant = Color(0xFFC4C9D2)
)

private val DarkFallbackColors = darkColorScheme(
    primary = Color(0xFF9ECAFF),
    onPrimary = Color(0xFF00315B),
    primaryContainer = Color(0xFF004881),
    onPrimaryContainer = Color(0xFFD2E4FF),
    secondary = Color(0xFFB3CAE5),
    onSecondary = Color(0xFF1D3348),
    secondaryContainer = Color(0xFF344A60),
    onSecondaryContainer = Color(0xFFCFE6FF),
    tertiary = Color(0xFFD7BEE4),
    onTertiary = Color(0xFF3B2947),
    tertiaryContainer = Color(0xFF533F5F),
    onTertiaryContainer = Color(0xFFF3DAFF),
    background = Color(0xFF111419),
    onBackground = Color(0xFFE2E5EC),
    surface = Color(0xFF111419),
    onSurface = Color(0xFFE2E5EC),
    surfaceVariant = Color(0xFF282D35),
    onSurfaceVariant = Color(0xFFC3C8D1),
    surfaceContainerLowest = Color(0xFF0C0E12),
    surfaceContainerLow = Color(0xFF171B21),
    surfaceContainer = Color(0xFF1B2027),
    surfaceContainerHigh = Color(0xFF252A33),
    surfaceContainerHighest = Color(0xFF2F3540),
    outline = Color(0xFF8D929B),
    outlineVariant = Color(0xFF3A404A)
)

private fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF07080A),
    surfaceContainer = Color(0xFF0D0F13),
    surfaceContainerHigh = Color(0xFF15181E),
    surfaceContainerHighest = Color(0xFF1E222A),
    outlineVariant = Color(0xFF2A2E37)
)

private val RssIdeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun scaledTypography(preset: TextSizePreset): Typography {
    val s = preset.scaleMultiplier
    val ff = FontFamily.SansSerif
    return Typography(
        headlineMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Bold,
            fontSize = (26f * s).sp,
            lineHeight = (32f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Normal,
            fontSize = (15.5f * s).sp,
            lineHeight = (23f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = ff,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp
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
            fontSize = (13.5f * s).sp,
            lineHeight = (18f * s).sp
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
