package io.github.toanhp123.finote.ui.settings.trash.logic

import io.github.toanhp123.finote.domain.trash.model.TrashItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The items deleted on one local day, in the order the use case gave them. */
data class TrashDay(
    val date: LocalDate,
    val items: List<TrashItem>,
) {
    // The items are financial data: they must never reach a log or crash report.
    override fun toString() = "TrashDay(date=$date, items=${items.size})"
}

/** Groups newest-first [items] by the local day in [zone] they were deleted. */
fun trashDays(
    items: List<TrashItem>,
    zone: ZoneId,
): List<TrashDay> =
    items
        .groupBy { Instant.ofEpochMilli(it.deletedAt).atZone(zone).toLocalDate() }
        .map { (date, ofDay) -> TrashDay(date, ofDay) }
