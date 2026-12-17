package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class OverviewMoneyTest {
    private fun bucket(
        amount: Long,
        id: String = "c",
    ) = BucketTotal(ReportFilter.ByCategory(id), amount)

    @Test
    fun `positive total leaves negative buckets out`() {
        val buckets = listOf(bucket(100_000), bucket(50_000), bucket(-30_000), bucket(0))

        assertEquals(150_000L, positiveTotal(buckets))
    }

    @Test
    fun `share rounds half up`() {
        assertEquals(13, share(1, 8)) // 12.5
        assertEquals(11, share(1, 9)) // 11.1
        assertEquals(100, share(500, 500))
    }

    @Test
    fun `no share passes 100 with a negative bucket present`() {
        val buckets = listOf(bucket(100_000), bucket(50_000), bucket(-30_000))
        val total = positiveTotal(buckets)

        val shares = buckets.mapNotNull { share(it.amount, total) }

        assertEquals(listOf(67, 33), shares)
        assertTrue(shares.all { it <= 100 })
    }

    @Test
    fun `a zero or negative bucket has no share`() {
        assertNull(share(-30_000, 150_000))
        assertNull(share(0, 150_000))
    }

    @Test
    fun `no positive total means no share`() {
        assertNull(share(10, 0))
        assertNull(share(10, -5))
    }

    @Test
    fun `top share floors the top three over the positive total`() {
        // 820 of 1.000: the three largest of five.
        val buckets = listOf(400, 250, 170, 100, 80).map { bucket(it * 1_000L) }

        assertEquals(82, topShareOf(buckets))
        // 6 of 7 is 85,71...: floored, not rounded.
        assertEquals(85, topShareOf(listOf(bucket(3), bucket(2), bucket(1), bucket(1))))
    }

    @Test
    fun `top share takes the largest buckets whatever their order`() {
        val buckets = listOf(80, 170, 250, 100, 400).map { bucket(it * 1_000L) }

        assertEquals(82, topShareOf(buckets))
    }

    @Test
    fun `top share leaves non positive buckets out and is 100 with three or fewer`() {
        assertEquals(100, topShareOf(listOf(bucket(10), bucket(20), bucket(-30), bucket(0))))
    }

    @Test
    fun `top share is null without a positive bucket`() {
        assertNull(topShareOf(emptyList()))
        assertNull(topShareOf(listOf(bucket(0), bucket(-5))))
    }

    @Test
    fun `top share does not overflow near the long range`() {
        val huge = Long.MAX_VALUE / 4
        val buckets = List(4) { bucket(huge) }

        assertEquals(75, topShareOf(buckets))
        assertEquals(100, topShareOf(listOf(bucket(Long.MAX_VALUE / 2), bucket(Long.MAX_VALUE / 2))))
    }

    private fun column(hasRows: Boolean) = TrendColumn(YearMonth.of(2026, 11), 0, 0, hasRows)

    @Test
    fun `trend shows with two months that hold rows`() {
        assertFalse(isTrendShown(emptyList()))
        assertFalse(isTrendShown(listOf(column(true))))
        assertFalse(isTrendShown(listOf(column(false), column(false), column(true))))
        assertTrue(isTrendShown(listOf(column(true), column(false), column(true))))
    }
}
