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
    val intensity: GlassIntensity = GlassIntensity.HIGH,
    val isDark: Boolean = false,
    val isAmoled: Boolean = false,
    val performanceMode: Boolean = false,
    val reducedAnimations: Boolean = false,
    val profileEffectsEnabled: Boolean = true
)

val LocalGlassConfig = staticCompositionLocalOf { GlassRuntimeConfig() }
val LocalHasLiquidBackdrop = staticCompositionLocalOf { false }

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
    val GlassSky = Color(0xFF38BDF8)
    val GlassIndigo = Color(0xFF6366F1)
    val GlassIris = Color(0xFF8B5CF6)
    val GlassMint = Color(0xFF2DD4BF)
    val GlassRose = Color(0xFFF472B6)
}

private val LightFallbackColors = lightColorScheme(
    primary = Color(0xFF1F2937),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEFF4FA),
    onPrimaryContainer = Color(0xFF1A1F36),
    secondary = Color(0xFF4F566B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBF0F7),
    onSecondaryContainer = Color(0xFF1A1F36),
    tertiary = Color(0xFF2563EB),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF141824),
    surface = Color(0xFFF7F9FD),
    onSurface = Color(0xFF141824),
    surfaceVariant = Color(0xFFEBF0F7),
    onSurfaceVariant = Color(0xFF556076),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8FC),
    surfaceContainer = Color(0xFFF1F5FB),
    surfaceContainerHigh = Color(0xFFE8EEF7),
    surfaceContainerHighest = Color(0xFFDFE7F3),
    outline = Color(0xFFC7D2E0),
    outlineVariant = Color(0xFFD9E2EE),
    error = Color(0xFFCD3D64),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkFallbackColors = darkColorScheme(
    primary = Color(0xFFF1F5F9),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E293B),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFFCBD5E1),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = Color(0xFF172554),
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF0B0F17),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0E131D),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1A2232),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF06090F),
    surfaceContainerLow = Color(0xFF111827),
    surfaceContainer = Color(0xFF161E2E),
    surfaceContainerHigh = Color(0xFF1E283B),
    surfaceContainerHighest = Color(0xFF26334A),
    outline = Color(0xFF3B475E),
    outlineVariant = Color(0xFF293448),
    error = Color(0xFFF85149),
    onError = Color(0xFF260909),
    errorContainer = Color(0xFF2B1418),
    onErrorContainer = Color(0xFFFCA5A5)
)

private fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A0F),
    surfaceContainer = Color(0xFF0D1119),
    surfaceContainerHigh = Color(0xFF151C28),
    surfaceContainerHighest = Color(0xFF1E2736),
    outlineVariant = Color(0xFF232C3C)
)

private val RssIdeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
