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
    primary = Color(0xFF09090B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECEEF2),
    onPrimaryContainer = Color(0xFF09090B),
    secondary = Color(0xFF525560),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3F4F6),
    onSecondaryContainer = Color(0xFF181920),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEEF2FF),
    onTertiaryContainer = Color(0xFF1E1B4B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF09090B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFF1F2F5),
    onSurfaceVariant = Color(0xFF636670),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFB),
    surfaceContainer = Color(0xFFF4F5F7),
    surfaceContainerHigh = Color(0xFFECEEF2),
    surfaceContainerHighest = Color(0xFFE4E6EB),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkFallbackColors = darkColorScheme(
    primary = Color(0xFFFAFAFC),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF1C1E26),
    onPrimaryContainer = Color(0xFFFAFAFC),
    secondary = Color(0xFFA1A6B3),
    onSecondary = Color(0xFF09090B),
    secondaryContainer = Color(0xFF15171D),
    onSecondaryContainer = Color(0xFFE4E6EE),
    tertiary = Color(0xFF8B99F8),
    onTertiary = Color(0xFF0B0F26),
    tertiaryContainer = Color(0xFF1B1F33),
    onTertiaryContainer = Color(0xFFD8DFFF),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFF4F4F6),
    surface = Color(0xFF09090B),
    onSurface = Color(0xFFF4F4F6),
    surfaceVariant = Color(0xFF171920),
    onSurfaceVariant = Color(0xFF8B8E99),
    surfaceContainerLowest = Color(0xFF050507),
    surfaceContainerLow = Color(0xFF0E0F13),
    surfaceContainer = Color(0xFF111216),
    surfaceContainerHigh = Color(0xFF171920),
    surfaceContainerHighest = Color(0xFF1F212A),
    outline = Color(0xFF343744),
    outlineVariant = Color(0xFF21232D),
    error = Color(0xFFF87171),
    onError = Color(0xFF260909),
    errorContainer = Color(0xFF271316),
    onErrorContainer = Color(0xFFFCA5A5)
)

private fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF070709),
    surfaceContainer = Color(0xFF0C0D10),
    surfaceContainerHigh = Color(0xFF121318),
    surfaceContainerHighest = Color(0xFF191B22),
    outlineVariant = Color(0xFF1D1F28)
)

private val RssIdeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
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
