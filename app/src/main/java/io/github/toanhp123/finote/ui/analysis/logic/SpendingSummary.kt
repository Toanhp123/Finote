package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter

/**
 * The largest positive change against the same period of last month, the first bucket on a tie. Only a bucket with a
 * baseline compares, and none with future rows: the rule of the change chips on the bucket rows.
 */
fun biggestRise(report: MonthReport): BucketRise? {
    if (report.hasFutureRows) return null
    return report.buckets
        .mapNotNull { bucket ->
            report.bucketsSamePeriodLastMonth[bucket.filter]?.let { last ->
                BucketRise(bucket.filter, Math.subtractExact(bucket.amount, last))
            }
        }.filter { it.amount > 0 }
        .maxByOrNull { it.amount }
}

/** Spending over the days the pace curve covers, floored; null when that is not positive. */
fun averagePerDay(pace: Pace): Long? {
    val spent = pace.thisMonth.lastOrNull() ?: return null
    return (spent / pace.thisMonth.size).takeIf { it > 0 }
}

/** The bucket that grew most, and by how much. */
data class BucketRise(
    val filter: ReportFilter,
    val amount: Long,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "BucketRise(filter=$filter)"
}
