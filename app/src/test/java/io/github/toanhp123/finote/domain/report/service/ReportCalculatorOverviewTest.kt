package io.github.toanhp123.finote.domain.report.service

import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ReportCalculatorOverviewTest {
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")
    private var nextId = 0

    // Noon in Vietnam, so the UTC date is the local date.
    private fun at(date: String) = Instant.parse("${date}T05:00:00Z").toEpochMilli()

    private fun row(
        date: String,
        amount: Long,
        category: String? = "a",
        type: TransactionType = TransactionType.EXPENSE,
        fee: Long = 0,
    ): Transaction =
        tx(type, amount, fee = fee, to = if (type == TransactionType.TRANSFER) B else null, at = at(date))
            .copy(id = "t${nextId++}", categoryId = category)

    private fun category(id: String) =
        Category(id, id, null, "", 0, CategoryType.EXPENSE, null, false, false, 0, 0, 0, null)

    private fun input(vararg rows: Transaction) = ReportInput(rows.toList(), emptySet(), listOf(category("a")), vn)

    private fun report(
        input: ReportInput,
        month: String,
        today: String,
    ) = ReportCalculator.monthReport(input, YearMonth.parse(month), LocalDate.parse(today))

    private val food = ReportFilter.ByCategory("a")

    @Test
    fun `same period sums last month up to today's day`() {
        val r =
            report(
                input(row("2026-10-10", 100), row("2026-10-15", 200), row("2026-10-20", 400)),
                month = "2026-11",
                today = "2026-11-15",
            )
        assertEquals(mapOf<ReportFilter, Long>(food to 300L), r.bucketsSamePeriodLastMonth)
    }

    @Test
    fun `a refund lowers its bucket in the same period`() {
        val r =
            report(
                input(row("2026-10-05", 500), row("2026-10-08", 120, type = TransactionType.REFUND)),
                month = "2026-11",
                today = "2026-11-15",
            )
        assertEquals(mapOf<ReportFilter, Long>(food to 380L), r.bucketsSamePeriodLastMonth)
    }

    @Test
    fun `31-day current month against a 30-day previous one`() {
        val r =
            report(
                input(row("2026-11-01", 10), row("2026-11-30", 20)),
                month = "2026-12",
                today = "2026-12-31",
            )
        assertEquals(mapOf<ReportFilter, Long>(food to 30L), r.bucketsSamePeriodLastMonth)
    }

    @Test
    fun `february cutoff`() {
        val r =
            report(
                input(row("2026-02-01", 10), row("2026-02-28", 20)),
                month = "2026-03",
                today = "2026-03-30",
            )
        assertEquals(mapOf<ReportFilter, Long>(food to 30L), r.bucketsSamePeriodLastMonth)
    }

    @Test
    fun `past month stops at its own length, so the 31st of the previous month does not count`() {
        // Viewing November 2026 (30 days) from December: October 31 is past the 30-day cutoff, October 30 is not.
        val r =
            report(
                input(row("2026-10-01", 10), row("2026-10-30", 20), row("2026-10-31", 40)),
                month = "2026-11",
                today = "2026-12-05",
            )
        assertEquals(mapOf<ReportFilter, Long>(food to 30L), r.bucketsSamePeriodLastMonth)
    }

    @Test
    fun `the bucket baseline equals the pace same-period total`() {
        val data = input(row("2026-10-10", 100), row("2026-10-15", 200), row("2026-10-20", 400), row("2026-11-03", 50))
        listOf("2026-11" to "2026-11-15", "2026-11" to "2026-12-05").forEach { (month, today) ->
            val r = report(data, month = month, today = today)

            assertEquals(r.pace.lastMonth.last(), r.bucketsSamePeriodLastMonth.values.sum())
        }
    }

    @Test
    fun `uncategorized count equals rows`() {
        val data =
            input(
                row("2026-11-02", 10, category = "gone"),
                row("2026-11-03", 20, category = null),
                row("2026-11-04", 30, category = null, type = TransactionType.REFUND),
                row("2026-11-05", 40, category = "a"),
            )
        val r = report(data, month = "2026-11", today = "2026-11-15")
        val expected = ReportCalculator.rows(data, YearMonth.of(2026, 11), ReportFilter.Uncategorized).rows.size
        assertEquals(3, expected)
        assertEquals(expected, r.uncategorizedCount)
    }

    @Test
    fun `uncategorized income is counted apart from spending`() {
        val data =
            input(
                row("2026-11-02", 10, category = null),
                row("2026-11-03", 20, category = null, type = TransactionType.INCOME),
                row("2026-11-04", 30, category = "gone", type = TransactionType.INCOME),
                row("2026-10-04", 40, category = null, type = TransactionType.INCOME),
            )
        val r = report(data, month = "2026-11", today = "2026-11-15")
        val rows = ReportCalculator.rows(data, YearMonth.of(2026, 11), ReportFilter.UncategorizedIncome).rows

        assertEquals(1, r.uncategorizedCount)
        assertEquals(2, r.uncategorizedIncomeCount)
        assertEquals(rows.size, r.uncategorizedIncomeCount)
    }

    @Test
    fun `hasRows is true for a fee-less transfer only`() {
        val r =
            report(
                input(row("2026-11-02", 1_000, category = null, type = TransactionType.TRANSFER)),
                "2026-11",
                "2026-11-15",
            )
        assertTrue(r.hasRows)
        assertEquals(0L, r.expense)
    }

    @Test
    fun `hasRows is false for an empty month`() {
        assertFalse(report(input(), "2026-11", "2026-11-15").hasRows)
    }

    @Test
    fun `hasRows is false when every row is excluded from analytics`() {
        val excluded = row("2026-11-02", 100).copy(isExcludedFromAnalytics = true)
        assertFalse(report(input(excluded), "2026-11", "2026-11-15").hasRows)
    }
}
