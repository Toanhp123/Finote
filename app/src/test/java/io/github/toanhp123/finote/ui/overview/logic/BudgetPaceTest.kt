package io.github.toanhp123.finote.ui.overview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BudgetPaceTest {
    // 3.000.000 over 30 days: 100.000 a day; on the 15th the pace is 1.500.000.
    private val available = 3_000_000L
    private val midMonth = LocalDate.of(2026, 11, 15)
    private val pace = 1_500_000L

    @Test
    fun `paceAt day 1 and the last day`() {
        assertEquals(100_000, paceAt(available, 1, 30))
        assertEquals(available, paceAt(available, 30, 30))
    }

    @Test
    fun `paceAt floors the division`() {
        assertEquals(333, paceAt(1_000, 1, 3))
    }

    @Test
    fun `pacePoints has one point per day and ends at the available amount`() {
        val points = pacePoints(available, 30)

        assertEquals(30, points.size)
        assertEquals(100_000, points.first())
        assertEquals(available, points.last())
        assertEquals(points.sorted(), points)
    }

    @Test
    fun `faster than the pace`() {
        assertEquals(PaceVerdict.Faster(300_000), paceVerdictOf(pace + 300_000, available, midMonth))
    }

    @Test
    fun `slower than the pace`() {
        assertEquals(PaceVerdict.Slower(500_000), paceVerdictOf(pace - 500_000, available, midMonth))
    }

    @Test
    fun `on pace under 1 percent of the available amount`() {
        assertEquals(PaceVerdict.OnPace, paceVerdictOf(pace + 29_999, available, midMonth))
        assertEquals(PaceVerdict.OnPace, paceVerdictOf(pace - 29_999, available, midMonth))
        assertEquals(PaceVerdict.OnPace, paceVerdictOf(pace, available, midMonth))
        assertEquals(PaceVerdict.Faster(30_000), paceVerdictOf(pace + 30_000, available, midMonth))
        assertEquals(PaceVerdict.Slower(30_000), paceVerdictOf(pace - 30_000, available, midMonth))
    }

    @Test
    fun `no verdict when available is not positive`() {
        assertNull(paceVerdictOf(1_000, 0, midMonth))
        assertNull(paceVerdictOf(1_000, -5, midMonth))
    }

    @Test
    fun `large available does not overflow`() {
        val huge = Long.MAX_VALUE / 31

        assertEquals(huge, paceAt(huge, 31, 31))
        // Even a limit at the top of the range: the multiply is exact, never wrapped.
        assertEquals(Long.MAX_VALUE, paceAt(Long.MAX_VALUE, 31, 31))
        assertEquals(Long.MAX_VALUE / 2, paceAt(Long.MAX_VALUE, 15, 30))
    }

    @Test
    fun `a gap too large to compare is not on pace`() {
        val verdict = paceVerdictOf(0, Long.MAX_VALUE, midMonth)

        assertTrue(verdict is PaceVerdict.Slower)
        assertFalse(verdict == PaceVerdict.OnPace)
    }

    @Test
    fun `toString hides the amount`() {
        assertEquals("Faster", PaceVerdict.Faster(123_456).toString())
        assertEquals("Slower", PaceVerdict.Slower(123_456).toString())
    }
}
