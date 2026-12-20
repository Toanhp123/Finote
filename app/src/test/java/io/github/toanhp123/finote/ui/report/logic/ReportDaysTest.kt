package io.github.toanhp123.finote.ui.report.logic

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReportDaysTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun row(
        id: String,
        at: String,
    ) = ReportRow(tx(TransactionType.EXPENSE, 10_000, at = Instant.parse(at).toEpochMilli()).copy(id = id), 10_000)

    @Test
    fun `rows group by local day, newest first`() {
        // Newest first, as the use case delivers them.
        val rows =
            listOf(
                row("a", "2026-12-07T05:00:00Z"),
                row("b", "2026-12-07T03:00:00Z"),
                row("c", "2026-12-05T05:00:00Z"),
            )

        val days = rows.byDay(zone)

        assertEquals(listOf(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 5)), days.map { it.date })
        assertEquals(listOf(listOf("a", "b"), listOf("c")), days.map { day -> day.rows.map { it.transaction.id } })
    }

    @Test
    fun `a row at 23h59 local stays on its day`() {
        // 16:59 UTC is 23:59 local on the 6th, 17:00 UTC is 00:00 local on the 7th; grouping by UTC would merge them.
        val days = listOf(row("next", "2026-12-06T17:00:00Z"), row("late", "2026-12-06T16:59:00Z")).byDay(zone)

        assertEquals(
            mapOf(LocalDate.of(2026, 12, 7) to "next", LocalDate.of(2026, 12, 6) to "late"),
            days.associate {
                it.date to
                    it.rows
                        .single()
                        .transaction.id
            },
        )
    }
}
