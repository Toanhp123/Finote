package io.github.toanhp123.finote.domain.networth.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.account.service.BalanceCalculator
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import java.util.Locale

class NetWorthCalculatorTest {
    private val now = YearMonth.of(2026, 11)

    private fun row(
        accountId: String,
        month: String,
        closing: Long,
    ) = MonthlyBalance(
        accountId = accountId,
        monthYear = month,
        openingBalance = 0,
        closingBalance = closing,
        totalIncome = 0,
        totalExpense = 0,
        totalTransferIn = 0,
        totalTransferOut = 0,
    )

    private fun months(
        accounts: List<Account>,
        rows: List<MonthlyBalance>,
    ) = NetWorthCalculator.months(accounts, rows, now)

    private fun List<NetWorthMonth>.totals() = map { it.total }

    @Test
    fun `no counted account gives an empty list`() {
        val ignored = testAccount(id = "a").copy(isIgnored = true)
        assertTrue(months(listOf(ignored), listOf(row("a", "2026-10", 5))).isEmpty())
    }

    @Test
    fun `account with no rows counts its initial balance in every month`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val b = testAccount(id = "b", initialBalance = 100)
        val rows = listOf(row("a", "2026-09", 10), row("a", "2026-10", 20), row("a", "2026-11", 30))
        assertEquals(listOf(110L, 120L, 130L), months(listOf(a, b), rows).totals())
    }

    @Test
    fun `month without a row carries the last closing balance`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val result = months(listOf(a), listOf(row("a", "2026-09", 50), row("a", "2026-11", 80)))
        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), now), result.map { it.month })
        assertEquals(listOf(50L, 50L, 80L), result.totals())
    }

    @Test
    fun `account added later does not jump`() {
        val a = testAccount(id = "a", initialBalance = 1_000)
        val b = testAccount(id = "b", initialBalance = 500)
        val aRows =
            (1..11).map { row("a", "2026-%02d".format(Locale.ROOT, it), if (it < 10) 1_000 else 1_200) }
        val result = months(listOf(a, b), aRows + row("b", "2026-10", 600))
        val september = result.single { it.month == YearMonth.of(2026, 9) }
        val october = result.single { it.month == YearMonth.of(2026, 10) }
        assertEquals(1_500L, september.total)
        assertEquals(1_800L, october.total)
        assertEquals(300L, october.change)
        assertEquals(0L, result.last().change)
    }

    @Test
    fun `ignored and excluded accounts are left out of every month`() {
        val counted = testAccount(id = "a", initialBalance = 0)
        val ignored = testAccount(id = "b", initialBalance = 7).copy(isIgnored = true)
        val excluded = testAccount(id = "c", initialBalance = 9).copy(isExcludedFromNetWorth = true)
        val rows = listOf(row("a", "2026-10", 10), row("b", "2026-09", 99), row("c", "2026-08", 99))
        val result = months(listOf(counted, ignored, excluded), rows)
        assertEquals(YearMonth.of(2026, 10), result.first().month)
        assertEquals(listOf(10L, 10L), result.totals())
    }

    @Test
    fun `deleted account is left out`() {
        val live = testAccount(id = "a", initialBalance = 5)
        val deleted = testAccount(id = "b", initialBalance = 9).copy(deletedAt = 1L)
        assertEquals(listOf(5L), months(listOf(live, deleted), emptyList()).totals())
    }

    @Test
    fun `archived account counts`() {
        val archived = testAccount(id = "a", initialBalance = 40).copy(isArchived = true)
        assertEquals(listOf(40L), months(listOf(archived), emptyList()).totals())
    }

    @Test
    fun `future row is dropped before the range`() {
        val a = testAccount(id = "a", initialBalance = 70)
        val result = months(listOf(a), listOf(row("a", "2026-12", 999)))
        assertEquals(listOf(NetWorthMonth(now, 70, null)), result)
    }

    @Test
    fun `first month has no change`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val result = months(listOf(a), listOf(row("a", "2026-10", 10), row("a", "2026-11", 25)))
        assertNull(result.first().change)
        assertEquals(15L, result.last().change)
    }

    @Test
    fun `negative card balance lowers the total below zero`() {
        val bank = testAccount(id = "a", initialBalance = 100)
        val card = testAccount(id = "b", initialBalance = 0)
        val result = months(listOf(bank, card), listOf(row("a", "2026-11", 100), row("b", "2026-11", -250)))
        assertEquals(-150L, result.single().total)
    }

    @Test
    fun `overflow throws ArithmeticException`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val b = testAccount(id = "b", initialBalance = 0)
        val rows = listOf(row("a", "2026-11", Long.MAX_VALUE), row("b", "2026-11", Long.MAX_VALUE))
        assertThrows(ArithmeticException::class.java) { months(listOf(a, b), rows) }
    }

    @Test
    fun `range over the month cap is clamped and older rows fold into the first month`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val result = months(listOf(a), listOf(row("a", "1900-01", 100)))
        assertEquals(BalanceCalculator.MAX_SNAPSHOT_MONTHS, result.size)
        assertEquals(now, result.last().month)
        assertEquals(now.minusMonths(BalanceCalculator.MAX_SNAPSHOT_MONTHS - 1L), result.first().month)
        assertEquals(100L, result.first().total)
        assertNull(result.first().change)
    }

    @Test
    fun `earliest row exactly at the month cap starts the range at its month`() {
        val a = testAccount(id = "a", initialBalance = 0)
        val start = now.minusMonths(BalanceCalculator.MAX_SNAPSHOT_MONTHS - 1L)
        val result = months(listOf(a), listOf(row("a", start.toString(), 7)))
        assertEquals(BalanceCalculator.MAX_SNAPSHOT_MONTHS, result.size)
        assertEquals(start, result.first().month)
        assertEquals(7L, result.first().total)
    }
}
