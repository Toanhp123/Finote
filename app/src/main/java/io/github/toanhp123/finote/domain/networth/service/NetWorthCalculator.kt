package io.github.toanhp123.finote.domain.networth.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.account.service.BalanceCalculator
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Pure net worth series over the counted accounts (live, not ignored, not excluded; archived ones count).
 * Money is VND `Long`; overflow throws [ArithmeticException].
 */
object NetWorthCalculator {
    /**
     * One entry per month, oldest first, from the earliest row of a counted account through [currentMonth]
     * (rows after it are dropped). No counted account gives an empty list. The range is clamped to the
     * last [BalanceCalculator.MAX_SNAPSHOT_MONTHS] months; rows before the clamp fold into the first month. An
     * unparsable `monthYear` of a counted account throws `DateTimeParseException`.
     */
    fun months(
        accounts: List<Account>,
        snapshots: List<MonthlyBalance>,
        currentMonth: YearMonth,
    ): List<NetWorthMonth> {
        val rowsByAccount = snapshots.groupBy { it.accountId }
        val cursors =
            accounts
                .filter { it.deletedAt == null && !it.isIgnored && !it.isExcludedFromNetWorth }
                .map { account ->
                    val rows =
                        rowsByAccount[account.id]
                            .orEmpty()
                            .map { YearMonth.parse(it.monthYear) to it.closingBalance }
                            .filter { it.first <= currentMonth }
                            .sortedBy { it.first }
                    Cursor(account.initialBalance, rows)
                }
        if (cursors.isEmpty()) return emptyList()

        val earliest = cursors.mapNotNull { it.firstMonth() }.minOrNull() ?: currentMonth
        val first = maxOf(earliest, currentMonth.minusMonths(BalanceCalculator.MAX_SNAPSHOT_MONTHS - 1L))
        val count = ChronoUnit.MONTHS.between(first, currentMonth) + 1
        var previous: Long? = null
        return (0 until count).map { offset ->
            val month = first.plusMonths(offset)
            val total = cursors.fold(0L) { sum, cursor -> Math.addExact(sum, cursor.balanceAt(month)) }
            NetWorthMonth(month, total, previous?.let { Math.subtractExact(total, it) }).also { previous = total }
        }
    }

    /** Walks one account's sorted rows once; months must be asked in ascending order. */
    private class Cursor(
        private var balance: Long,
        private val rows: List<Pair<YearMonth, Long>>,
    ) {
        private var next = 0

        fun firstMonth(): YearMonth? = rows.firstOrNull()?.first

        fun balanceAt(month: YearMonth): Long {
            while (next < rows.size && rows[next].first <= month) balance = rows[next++].second
            return balance
        }
    }
}
