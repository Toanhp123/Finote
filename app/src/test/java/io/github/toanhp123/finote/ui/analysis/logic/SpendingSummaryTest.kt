package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class SpendingSummaryTest {
    private val food = ReportFilter.ByCategory("food")
    private val travel = ReportFilter.ByCategory("travel")
    private val rent = ReportFilter.ByCategory("rent")

    private fun report(
        buckets: List<Pair<ReportFilter, Long>>,
        last: Map<ReportFilter, Long>,
        hasFutureRows: Boolean = false,
    ) = MonthReport(
        month = YearMonth.of(2026, 11),
        income = 0,
        expense = buckets.sumOf { it.second },
        net = 0,
        buckets = buckets.map { BucketTotal(it.first, it.second) },
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(null, emptyList(), emptyList()),
        hasFutureRows = hasFutureRows,
        bucketsSamePeriodLastMonth = last,
    )

    private fun pace(vararg thisMonth: Long) = Pace(null, thisMonth.toList(), emptyList())

    @Test
    fun `the biggest rise is the largest positive change, the first on a tie`() {
        val buckets = listOf(food to 900L, travel to 500L, rent to 300L, ReportFilter.Uncategorized to 800L)
        val last = mapOf<ReportFilter, Long>(food to 800L, travel to 200L, rent to 0L)

        // Food rose 100, travel 300, rent 300; uncategorized has no baseline. Travel comes before rent.
        assertEquals(BucketRise(travel, 300), biggestRise(report(buckets, last)))
    }

    @Test
    fun `no rise without a baseline, with only falls, or with future rows`() {
        val buckets = listOf(food to 900L)

        assertNull(biggestRise(report(buckets, emptyMap())))
        assertNull(biggestRise(report(buckets, mapOf(food to 1_000L))))
        assertNull(biggestRise(report(buckets, mapOf(food to 900L))))
        assertNull(biggestRise(report(buckets, mapOf(food to 1L), hasFutureRows = true)))
    }

    @Test
    fun `the average floors spending over the days covered`() {
        val days = LongArray(15) { 1_000_000L }

        assertEquals(66_666L, averagePerDay(pace(*days)))
    }

    @Test
    fun `no average when spending is zero or negative, or no day is covered`() {
        assertNull(averagePerDay(pace()))
        assertNull(averagePerDay(pace(0, 0)))
        assertNull(averagePerDay(pace(-5_000)))
        // It floors to nothing, so there is nothing to show.
        assertNull(averagePerDay(pace(0, 1)))
    }
}
