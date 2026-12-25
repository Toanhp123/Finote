package io.github.toanhp123.finote.domain.recurring.model

import java.time.LocalDate
import java.time.YearMonth

/** One plan with unpaid [dates] this month, in order. */
data class DueBill(
    val plan: RecurringPlan,
    val dates: List<LocalDate>,
) {
    val amount: Long = Math.multiplyExact(plan.amount, dates.size.toLong())

    override fun toString() = "DueBill(planId=${plan.id}, dates=$dates)"
}

/** The bills still due in [month]. [count] is plans, not dates. */
data class MonthDues(
    val month: YearMonth,
    val bills: List<DueBill>,
) {
    val total: Long = bills.fold(0L) { sum, bill -> Math.addExact(sum, bill.amount) }
    val count: Int get() = bills.size

    override fun toString() = "MonthDues(month=$month, count=$count)"
}
