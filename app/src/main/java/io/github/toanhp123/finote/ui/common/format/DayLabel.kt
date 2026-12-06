package io.github.toanhp123.finote.ui.common.format

import java.time.LocalDate
import java.util.Locale

/** The label of [date] for a day header: today and yesterday are words, any other day is formatted for [locale]. */
fun dayLabel(
    date: LocalDate,
    today: LocalDate,
    locale: Locale,
): DayLabel =
    when (date) {
        today -> {
            DayLabel.Today
        }

        today.minusDays(1) -> {
            DayLabel.Yesterday
        }

        else -> {
            DayLabel.Date(formatDayDate(date, today, locale))
        }
    }

/** What a day header says. Today and yesterday are words the screen takes from `strings.xml`. */
sealed interface DayLabel {
    data object Today : DayLabel

    data object Yesterday : DayLabel

    data class Date(
        val text: String,
    ) : DayLabel
}
