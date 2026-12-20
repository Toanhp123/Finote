package io.github.toanhp123.finote.ui.report.logic

import io.github.toanhp123.finote.domain.report.model.ReportRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The rows of one local day, in the order the use case gave them. */
data class ReportDay(
    val date: LocalDate,
    val rows: List<ReportRow>,
) {
    // The rows are financial data: they must never reach a log or crash report.
    override fun toString() = "ReportDay(date=$date, rows=${rows.size})"
}

/** Groups newest-first [rows] by their local day in [zone]. The days come newest first and each keeps its row order. */
fun List<ReportRow>.byDay(zone: ZoneId): List<ReportDay> =
    groupBy { Instant.ofEpochMilli(it.transaction.timestamp).atZone(zone).toLocalDate() }
        .map { (date, rows) -> ReportDay(date, rows) }
