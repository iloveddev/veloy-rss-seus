package kg.fs.veylo.rss.core.utils

import kg.fs.veylo.rss.domain.DateValidity
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

data class ParsedDateResult(
    val epochMillis: Long?,
    val validity: DateValidity
)

object DateTimeUtils {

    private val rfc1123Lenient = DateTimeFormatter.RFC_1123_DATE_TIME
    private val rfc822Variant = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("[EEE, ]d MMM yyyy HH:mm[:ss][ Z][ z]")
        .toFormatter(Locale.ENGLISH)

    private val isoDateOnly = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseRssOrIsoDate(raw: String?): ParsedDateResult {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() }
            ?: return ParsedDateResult(null, DateValidity.UNAVAILABLE)

        runCatching {
            val instant = Instant.parse(trimmed)
            return ParsedDateResult(instant.toEpochMilli(), DateValidity.EXACT)
        }

        runCatching {
            val odt = OffsetDateTime.parse(trimmed)
            return ParsedDateResult(odt.toInstant().toEpochMilli(), DateValidity.EXACT)
        }

        runCatching {
            val zdt = ZonedDateTime.parse(trimmed, rfc1123Lenient)
            return ParsedDateResult(zdt.toInstant().toEpochMilli(), DateValidity.EXACT)
        }

        runCatching {
            val zdt = ZonedDateTime.parse(trimmed, rfc822Variant)
            return ParsedDateResult(zdt.toInstant().toEpochMilli(), DateValidity.APPROXIMATE)
        }

        runCatching {
            val localDate = java.time.LocalDate.parse(trimmed, isoDateOnly)
            val instant = localDate.atStartOfDay(ZoneId.of("UTC")).toInstant()
            return ParsedDateResult(instant.toEpochMilli(), DateValidity.APPROXIMATE)
        }

        return ParsedDateResult(null, DateValidity.UNAVAILABLE)
    }

    fun formatCompactLocal(epochMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        val diffSeconds = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60 -> "${diffSeconds}s"
            diffSeconds < 3600 -> "${diffSeconds / 60}m"
            diffSeconds < 86_400 -> "${diffSeconds / 3600}h"
            diffSeconds < 604_800 -> "${diffSeconds / 86_400}d"
            else -> {
                val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                    .withLocale(Locale.getDefault())
                    .format(zdt)
            }
        }
    }

    fun formatFullLocal(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(Locale.getDefault())
            .format(zdt)
    }

    fun formatDateOnlyLocal(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .format(zdt)
    }
}
