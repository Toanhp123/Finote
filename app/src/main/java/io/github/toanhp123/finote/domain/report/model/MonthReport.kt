package io.github.toanhp123.finote.domain.report.model

import io.github.toanhp123.finote.domain.transaction.model.Transaction
import java.time.YearMonth

/**
 * One month of reporting. Money is VND. [expense] is net of refunds and includes fees; [net] is [income] minus it.
 * [buckets] add up to [expense]. [expenseByCategory] is keyed by leaf category id and leaves out uncategorized rows.
 * [hasFutureRows] is true when the month is the current one and holds a row dated after today.
 * [bucketsSamePeriodLastMonth] is the previous month's spending per bucket over the same days as the last-month
 * curve of [pace] (one cutoff, so the two baselines agree). [uncategorizedCount] counts the uncategorized
 * spending entries and [uncategorizedIncomeCount] the income ones; [hasRows] is true when any row counts.
 */
data class MonthReport(
    val month: YearMonth,
    val income: Long,
    val expense: Long,
    val net: Long,
    val buckets: List<BucketTotal>,
    val merchants: List<MerchantTotal>,
    val expenseByCategory: Map<String, Long>,
    val pace: Pace,
    val hasFutureRows: Boolean,
    val bucketsSamePeriodLastMonth: Map<ReportFilter, Long> = emptyMap(),
    val uncategorizedCount: Int = 0,
    val hasRows: Boolean = false,
    val incomeReport: IncomeReport = IncomeReport(),
    val uncategorizedIncomeCount: Int = 0,
) {
    // Money and merchant names must never reach a log or crash report.
    override fun toString() = "MonthReport(month=$month)"
}

/**
 * [sources] add up to `MonthReport.income`. [lastMonth] is the income of the same days of last month, or of all of it
 * from the last day of the month on. [percent] is the change of the income from it; null without a positive baseline.
 */
data class IncomeReport(
    val sources: List<BucketTotal> = emptyList(),
    val lastMonth: Long = 0,
    val percent: Int? = null,
) {
    override fun toString() = "IncomeReport(sources=${sources.size})"
}

/**
 * A spending bucket (`ByCategory`, `Uncategorized` or `TransferFees`) or an income source (`IncomeByCategory` or
 * `UncategorizedIncome`). [amount] may be zero or negative for a spending bucket.
 */
data class BucketTotal(
    val filter: ReportFilter,
    val amount: Long,
) {
    override fun toString() = "BucketTotal(filter=$filter)"
}

data class MerchantTotal(
    val name: String,
    val amount: Long,
) {
    override fun toString() = "MerchantTotal"
}

/** Cumulative spending per day, this month against last. [percent] is null when there is no basis to compare. */
data class Pace(
    val percent: Int?,
    val thisMonth: List<Long>,
    val lastMonth: List<Long>,
) {
    override fun toString() = "Pace(days=${thisMonth.size})"
}

/** One transaction as it counts in a slice: [amount] is its share in VND, negative for a refund. */
data class ReportRow(
    val transaction: Transaction,
    val amount: Long,
) {
    override fun toString() = "ReportRow(transaction=$transaction)"
}

data class ReportRows(
    val rows: List<ReportRow>,
    val total: Long,
) {
    override fun toString() = "ReportRows(rows=${rows.size})"
}
