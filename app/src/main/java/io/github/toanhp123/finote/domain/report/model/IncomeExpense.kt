package io.github.toanhp123.finote.domain.report.model

/** Income and expense of a list of rows, VND. [expense] is net of refunds and includes fees, so it can be negative. */
data class IncomeExpense(
    val income: Long,
    val expense: Long,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "IncomeExpense"
}
