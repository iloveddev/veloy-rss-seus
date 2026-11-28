package kg.fs.veylo.rss.core.utils

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

object ColorUtils {

    private val HEX_COLOR_REGEX = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")

    fun parseSafeHexColor(raw: String?): Color? {
        val trimmed = raw?.trim() ?: return null
        if (!HEX_COLOR_REGEX.matches(trimmed)) return null
        val hex = trimmed.removePrefix("#")
        return runCatching {
            val value = hex.toLong(16)
            if (hex.length == 6) {
                Color(0xFF000000L or value)
            } else {
                Color(value)
            }
        }.getOrNull()
    }

    /**
     * Ensures sufficient contrast against dark or light surfaces by nudging brightness
     * when a perk color would otherwise blend into the background.
     */
    fun ensureReadableOnSurface(candidate: Color, isDarkSurface: Boolean): Color {
        val lum = candidate.luminance()
        return if (isDarkSurface && lum < 0.18f) {
            candidate.copy(
                red = (candidate.red + 0.35f).coerceAtMost(1f),
                green = (candidate.green + 0.35f).coerceAtMost(1f),
                blue = (candidate.blue + 0.35f).coerceAtMost(1f)
            )
        } else if (!isDarkSurface && lum > 0.78f) {
            candidate.copy(
                red = (candidate.red * 0.62f),
                green = (candidate.green * 0.62f),
                blue = (candidate.blue * 0.62f)
            )
        } else {
            candidate
        }
    }
}
