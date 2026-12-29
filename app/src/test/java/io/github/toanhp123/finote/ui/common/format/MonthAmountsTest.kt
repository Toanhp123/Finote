package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.report.model.MonthAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

private val VIEWED = YearMonth.of(2026, 11)

class MonthAmountsTest {
    private fun month(
        before: Int,
        amount: Long,
        hasRows: Boolean = true,
    ) = MonthAmount(VIEWED.minusMonths(before.toLong()), amount, hasRows)

    @Test
    fun `the average leaves out the viewed month and months without rows`() {
        val months = listOf(month(3, 300), month(2, 0, hasRows = false), month(1, 100), month(0, 900))

        assertEquals(200L, earlierAverageOf(months, VIEWED))
    }

    @Test
    fun `a month with rows and no amount counts as zero`() {
        val months = listOf(month(2, 300), month(1, 0), month(0, 5_000))

        assertEquals(150L, earlierAverageOf(months, VIEWED))
    }

    @Test
    fun `a negative month lowers the average`() {
        val months = listOf(month(2, 100), month(1, -201), month(0, 900))

        assertEquals(-51L, earlierAverageOf(months, VIEWED))
    }

    @Test
    fun `no average without an earlier month`() {
        assertNull(earlierAverageOf(listOf(month(1, 0, hasRows = false), month(0, 900)), VIEWED))
        assertNull(earlierAverageOf(emptyList(), VIEWED))
    }

    @Test
    fun `not shown under two months with rows, or when every amount is zero`() {
        assertFalse(isMonthsShown(listOf(month(1, 0, hasRows = false), month(0, 900))))
        assertFalse(isMonthsShown(listOf(month(1, 0), month(0, 0))))
        assertTrue(isMonthsShown(listOf(month(1, -100), month(0, 0))))
    }
}
