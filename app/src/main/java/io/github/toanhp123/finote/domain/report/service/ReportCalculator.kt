package io.github.toanhp123.finote.domain.report.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.report.model.ReportRows
import io.github.toanhp123.finote.domain.report.model.categoryIdOrNull
import io.github.toanhp123.finote.domain.report.model.isIncome
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val TOP_MERCHANTS = 5
private const val PERCENT = 100L

/** The accounts whose rows a report leaves out. */
internal fun List<Account>.ignoredIds(): Set<String> = filter { it.isIgnored }.mapTo(HashSet()) { it.id }

/**
 * The one place that decides what counts as income and expense in a report. Pure math. Long overflow throws
 * [ArithmeticException]. A refund lowers its bucket and the expense; a transfer adds only its fee, like `groupByDay`.
 * A refund is never income.
 */
object ReportCalculator {
    fun monthReport(
        input: ReportInput,
        month: YearMonth,
        today: LocalDate,
    ): MonthReport {
        val kept = keptRows(input, month)
        val entries = entriesOf(kept, input.categories)
        val incomeEntries = incomeEntriesOf(kept, input.categories)
        val income = incomeEntries.sumExact { it.amount }
        val expense = entries.sumExact { it.amount }
        val lastKept = keptRows(input, month.minusMonths(1))
        val lastEntries = entriesOf(lastKept, input.categories)
        return MonthReport(
            month = month,
            income = income,
            expense = expense,
            net = Math.subtractExact(income, expense),
            buckets = bucketsOf(entries),
            merchants = merchantsOf(entries),
            expenseByCategory = expenseByCategoryOf(entries),
            pace = paceOf(input, month, today, entries, lastEntries),
            hasFutureRows = month == YearMonth.from(today) && kept.any { it.localDate(input.zone) > today },
            bucketsSamePeriodLastMonth = samePeriodBuckets(lastEntries, lastDaysOf(month, today), input.zone),
            uncategorizedCount = entries.count { it.bucket == ReportFilter.Uncategorized },
            hasRows = kept.isNotEmpty(),
            incomeReport =
                incomeReportOf(incomeEntries, incomeEntriesOf(lastKept, input.categories), month, today, input.zone),
            uncategorizedIncomeCount = incomeEntries.count { it.bucket == ReportFilter.UncategorizedIncome },
        )
    }

    /**
     * From its last day on, a month compares with all of the one before it: pay on the 31st is one lump sum, so the
     * pace's cap at the shorter month would drop a whole salary.
     */
    private fun incomeReportOf(
        entries: List<Entry>,
        lastEntries: List<Entry>,
        month: YearMonth,
        today: LocalDate,
        zone: ZoneId,
    ): IncomeReport {
        val isWhole = cutoffOf(month, today) == month.lengthOfMonth()
        val lastDays = if (isWhole) month.minusMonths(1).lengthOfMonth() else lastDaysOf(month, today)
        val lastMonth = lastEntries.filter { it.tx.localDate(zone).dayOfMonth <= lastDays }.sumExact { it.amount }
        return IncomeReport(bucketsOf(entries), lastMonth, percentOf(entries.sumExact { it.amount }, lastMonth))
    }

    /** The change from [last] to [current] in percent, half up. Null without a positive baseline. */
    private fun percentOf(
        current: Long,
        last: Long,
    ): Int? =
        if (last <= 0) {
            null
        } else {
            BigDecimal
                .valueOf(Math.subtractExact(current, last))
                .multiply(BigDecimal.valueOf(PERCENT))
                .divide(BigDecimal.valueOf(last), 0, RoundingMode.HALF_UP)
                .takeIf { it.abs() <= BigDecimal(Int.MAX_VALUE) } // a tiny baseline is no real baseline
                ?.toInt()
        }

    /** Last month's spending per bucket over the same days as the pace curve ([lastDaysOf]). */
    private fun samePeriodBuckets(
        lastEntries: List<Entry>,
        lastDays: Int,
        zone: ZoneId,
    ): Map<ReportFilter, Long> =
        lastEntries
            .filter { it.tx.localDate(zone).dayOfMonth <= lastDays }
            .groupBy { it.bucket }
            .mapValues { (_, group) -> group.sumExact { it.amount } }

    // The days of [month] the pace covers: today's day in the current month, the whole month in a past one.
    private fun cutoffOf(
        month: YearMonth,
        today: LocalDate,
    ) = if (month < YearMonth.from(today)) month.lengthOfMonth() else today.dayOfMonth

    // The same-period rule for the pace, the bucket baseline and a running month's income: the cutoff, capped at the
    // previous month's length.
    private fun lastDaysOf(
        month: YearMonth,
        today: LocalDate,
    ) = minOf(cutoffOf(month, today), month.minusMonths(1).lengthOfMonth())

    /** The rows behind one [filter] of [month], newest first, with their share of it. Totals match `monthReport`. */
    fun rows(
        input: ReportInput,
        month: YearMonth,
        filter: ReportFilter,
    ): ReportRows {
        val kept = keptRows(input, month)
        val entries =
            if (filter.isIncome) incomeEntriesOf(kept, input.categories) else entriesOf(kept, input.categories)
        val picked =
            when (filter) {
                is ReportFilter.ByMerchant -> entries.filter { it.isPrincipal && it.tx.merchantName == filter.name }
                ReportFilter.AllSpending -> entries
                else -> entries.filter { it.bucket == filter }
            }
        val rows =
            picked
                .sortedWith(
                    compareByDescending<Entry> { it.tx.timestamp }
                        .thenByDescending { it.tx.createdAt }
                        .thenByDescending { it.tx.id },
                ).map { ReportRow(it.tx, it.amount) }
        return ReportRows(rows, rows.sumExact { it.amount })
    }

    /**
     * Income and expense of [rows] by the report rules, with no month or ignored-account rule: the caller picks the
     * rows. [accountId] is the filtered account, null for all; a fee counts only from its source account.
     * Overflow, or an expense of `Long.MIN_VALUE` (the UI negates it), throws [ArithmeticException].
     */
    fun totals(
        rows: List<Transaction>,
        accountId: String?,
    ): IncomeExpense {
        var income = 0L
        var expense = 0L
        for (row in rows.filter { it.deletedAt == null && !it.isExcludedFromAnalytics }) {
            when (row.type) {
                TransactionType.INCOME -> income = Math.addExact(income, row.amount)
                TransactionType.EXPENSE -> expense = Math.addExact(expense, row.amount)
                TransactionType.REFUND -> expense = Math.subtractExact(expense, row.amount)
                TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> Unit
            }
            if (accountId == null || row.accountId == accountId) expense = Math.addExact(expense, row.feeAmount)
        }
        if (expense == Long.MIN_VALUE) throw ArithmeticException("expense out of range")
        return IncomeExpense(income, expense)
    }

    /** Spending up to the same day of the previous month. A future row of the current month stays off the curve. */
    private fun paceOf(
        input: ReportInput,
        month: YearMonth,
        today: LocalDate,
        entries: List<Entry>,
        lastEntries: List<Entry>,
    ): Pace {
        val thisMonth = cumulative(entries, cutoffOf(month, today), input.zone)
        val lastDays = lastDaysOf(month, today)
        val lastMonth = if (lastEntries.isEmpty()) emptyList() else cumulative(lastEntries, lastDays, input.zone)
        val percent = lastMonth.lastOrNull()?.let { percentOf(thisMonth.last(), it) }
        return Pace(percent, thisMonth, lastMonth)
    }

    /** Running total for days 1..[days]; a day with no entry repeats the day before. */
    private fun cumulative(
        entries: List<Entry>,
        days: Int,
        zone: ZoneId,
    ): List<Long> {
        val perDay = entries.groupBy { it.tx.localDate(zone).dayOfMonth }
        var total = 0L
        return (1..days).map { day ->
            total = Math.addExact(total, perDay[day].orEmpty().sumExact { it.amount })
            total
        }
    }

    /** One slice of spending or income: [amount] is negative for a refund. A fee entry sits in `TransferFees`. */
    private class Entry(
        val tx: Transaction,
        val bucket: ReportFilter,
        val amount: Long,
    ) {
        val isPrincipal get() = bucket != ReportFilter.TransferFees
    }

    private fun keptRows(
        input: ReportInput,
        month: YearMonth,
    ): List<Transaction> =
        input.transactions.filter {
            it.deletedAt == null &&
                !it.isExcludedFromAnalytics &&
                it.accountId !in input.ignoredAccountIds &&
                YearMonth.from(it.localDate(input.zone)) == month
        }

    private fun entriesOf(
        kept: List<Transaction>,
        categories: List<Category>,
    ): List<Entry> {
        val byId = categories.associateBy { it.id }
        return kept.flatMap { tx ->
            val principal =
                when (tx.type) {
                    TransactionType.EXPENSE -> Entry(tx, bucketOf(tx, byId), tx.amount)
                    TransactionType.REFUND -> Entry(tx, bucketOf(tx, byId), -tx.amount)
                    TransactionType.INCOME, TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> null
                }
            val fee = if (tx.feeAmount > 0) Entry(tx, ReportFilter.TransferFees, tx.feeAmount) else null
            listOfNotNull(principal, fee)
        }
    }

    private fun incomeEntriesOf(
        kept: List<Transaction>,
        categories: List<Category>,
    ): List<Entry> {
        val byId = categories.associateBy { it.id }
        return kept.filter { it.type == TransactionType.INCOME }.map { tx ->
            val source =
                topCategoryId(tx, byId)?.let { ReportFilter.IncomeByCategory(it) } ?: ReportFilter.UncategorizedIncome
            Entry(tx, source, tx.amount)
        }
    }

    private fun bucketOf(
        tx: Transaction,
        byId: Map<String, Category>,
    ): ReportFilter = topCategoryId(tx, byId)?.let { ReportFilter.ByCategory(it) } ?: ReportFilter.Uncategorized

    /** A child rolls into its parent when the parent is known; null for an unknown category. */
    private fun topCategoryId(
        tx: Transaction,
        byId: Map<String, Category>,
    ): String? {
        val category = tx.categoryId?.let { byId[it] } ?: return null
        return category.parentId?.takeIf { it in byId } ?: category.id
    }

    private fun bucketsOf(entries: List<Entry>): List<BucketTotal> =
        entries
            .groupBy { it.bucket }
            .map { (filter, group) -> BucketTotal(filter, group.sumExact { it.amount }) }
            .sortedWith(
                compareByDescending<BucketTotal> { it.amount }
                    .thenBy { rank(it.filter) }
                    .thenBy { it.filter.categoryIdOrNull.orEmpty() },
            )

    private fun rank(filter: ReportFilter) =
        when (filter) {
            is ReportFilter.ByCategory, is ReportFilter.IncomeByCategory -> 0
            ReportFilter.Uncategorized, ReportFilter.UncategorizedIncome -> 1
            ReportFilter.TransferFees -> 2
            is ReportFilter.ByMerchant, ReportFilter.AllSpending -> error("this filter is not a bucket")
        }

    private fun merchantsOf(entries: List<Entry>): List<MerchantTotal> =
        entries
            .filter { it.isPrincipal && !it.tx.merchantName.isNullOrBlank() }
            .groupBy { it.tx.merchantName.orEmpty() }
            .map { (name, group) -> MerchantTotal(name, group.sumExact { it.amount }) }
            .filter { it.amount > 0 }
            .sortedWith(compareByDescending<MerchantTotal> { it.amount }.thenBy { it.name })
            .take(TOP_MERCHANTS)

    /** Keyed by leaf id. Only a category found in the list counts; a missing one is uncategorized alone. */
    private fun expenseByCategoryOf(entries: List<Entry>): Map<String, Long> =
        entries
            .filter { it.bucket is ReportFilter.ByCategory }
            .groupBy { it.tx.categoryId.orEmpty() }
            .mapValues { (_, group) -> group.sumExact { it.amount } }

    private fun <T> List<T>.sumExact(amount: (T) -> Long): Long =
        fold(0L) { acc, item -> Math.addExact(acc, amount(item)) }

    private fun Transaction.localDate(zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
}
