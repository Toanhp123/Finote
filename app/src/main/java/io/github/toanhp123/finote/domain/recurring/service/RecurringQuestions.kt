package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The open periods that need an answer on [today], by due date then name. */
fun recurringQuestions(
    plans: List<RecurringPlan>,
    open: List<RecurringPeriod>,
    accounts: Map<String, Account>,
    today: LocalDate,
): List<PeriodItem> {
    val planById = plans.associateBy { it.id }
    return open
        .mapNotNull { period ->
            val plan = planById[period.planId] ?: return@mapNotNull null
            val from = questionDate(plan, period, accounts)
            if (from == null || today < from) return@mapNotNull null
            PeriodItem(plan, period, ChronoUnit.DAYS.between(period.dueDate, today).toInt())
        }.sortedWith(compareBy({ it.period.dueDate }, { it.plan.name }))
}
