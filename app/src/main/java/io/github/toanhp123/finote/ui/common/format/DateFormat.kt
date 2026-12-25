package io.github.toanhp123.finote.ui.common.format

import android.icu.text.DateTimePatternGenerator
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private const val DAY_SKELETON = "MMddEEE"
private const val MONTH_DAY_SKELETON = "MMdd"
private const val DAY_YEAR_SKELETON = "yMMddEEE"
private const val MONTH_YEAR_SKELETON = "yMMMM"
private const val SHORT_MONTH_SKELETON = "MMM"
private const val VIETNAMESE = "vi"
private const val CHINESE = "zh"
private const val VIETNAMESE_MONTH_DAY_PATTERN = "dd/MM"

/** Weekday and day for [locale], with the year unless [date] is in the year of [today]. The locale sets the order. */
fun formatDayDate(
    date: LocalDate,
    today: LocalDate,
    locale: Locale,
): String {
    val skeleton = if (date.year == today.year) DAY_SKELETON else DAY_YEAR_SKELETON
    val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern(skeleton)
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

/** Day and month in digits: `05/12` in Vietnamese, the order and separator of the locale elsewhere. */
fun formatMonthDay(
    date: LocalDate,
    locale: Locale,
): String {
    // The CLDR pattern for Vietnamese is `dd-MM`; the app writes `dd/MM`.
    val pattern =
        if (locale.language == VIETNAMESE) {
            VIETNAMESE_MONTH_DAY_PATTERN
        } else {
            DateTimePatternGenerator.getInstance(locale).getBestPattern(MONTH_DAY_SKELETON)
        }
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

/** Month and year for [locale], such as `November 2026`. The locale sets the order. */
fun formatMonthYear(
    month: YearMonth,
    locale: Locale,
): String {
    val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern(MONTH_YEAR_SKELETON)
    return DateTimeFormatter.ofPattern(pattern, locale).format(month)
}

/** Month alone, short, for a chart axis: `T11` in Vietnamese, the locale's abbreviation elsewhere (`Nov`). */
fun formatShortMonth(
    month: YearMonth,
    locale: Locale,
): String {
    // Vietnamese has no CLDR abbreviation shorter than "tháng 11".
    if (locale.language == VIETNAMESE) return "T${month.monthValue}"
    val pattern = DateTimePatternGenerator.getInstance(locale).getBestPattern(SHORT_MONTH_SKELETON)
    return DateTimeFormatter.ofPattern(pattern, locale).format(month)
}

/** The month as a word: `tháng 11` in Vietnamese, the locale's full name elsewhere (`November`). */
fun formatMonthName(
    month: YearMonth,
    locale: Locale,
): String =
    when (locale.language) {
        // CLDR capitalizes the Vietnamese name, and it goes inside a sentence.
        VIETNAMESE -> "tháng ${month.monthValue}"

        // The full Chinese name is in characters (十一月); the rest of the app writes 11月.
        CHINESE -> formatShortMonth(month, locale)

        else -> month.month.getDisplayName(TextStyle.FULL, locale)
    }

/** A medium date such as `Nov 5, 2026`, in [locale]. */
fun formatMediumDate(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

/** The medium date of [epochMillis] in [zone], in [locale]. */
fun formatMediumDate(
    epochMillis: Long,
    zone: ZoneId,
    locale: Locale,
): String = formatMediumDate(Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate(), locale)

/** Short date and time of [epochMillis] in [zone], in [locale]. */
fun formatShortDateTime(
    epochMillis: Long,
    zone: ZoneId,
    locale: Locale,
): String =
    DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(zone)
        .format(Instant.ofEpochMilli(epochMillis))
