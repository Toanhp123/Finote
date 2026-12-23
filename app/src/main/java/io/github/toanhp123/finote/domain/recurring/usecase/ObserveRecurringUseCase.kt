package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.PlanItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.isUsable
import io.github.toanhp123.finote.domain.recurring.service.questionDate
import io.github.toanhp123.finote.domain.recurring.service.trackedAccount
import io.github.toanhp123.finote.domain.recurring.service.willWrite
import io.github.toanhp123.finote.domain.recurring.service.writesOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

class ObserveRecurringUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
    ) {
        /** The plans and the open periods, grouped as the list shows them on [today]. */
        operator fun invoke(today: LocalDate): Flow<RecurringOverview> =
            combine(
                repository.observePlans(),
                repository.observePeriods(),
                accounts.observeAccounts(),
            ) { plans, periods, accounts ->
                val open = periods.filter { it.status == PeriodStatus.OPEN }
                overview(plans, open, accounts.associateBy { it.id }, today)
            }

        private fun overview(
            plans: List<RecurringPlan>,
            open: List<RecurringPeriod>,
            accounts: Map<String, Account>,
            today: LocalDate,
        ): RecurringOverview {
            val planById = plans.associateBy { it.id }
            val questions =
                open.mapNotNull { period ->
                    val plan = planById[period.planId] ?: return@mapNotNull null
                    val from = questionDate(plan, period, accounts)
                    if (from == null || today < from) return@mapNotNull null
                    PeriodItem(plan, period, ChronoUnit.DAYS.between(period.dueDate, today).toInt())
                }
            val asked = questions.mapTo(HashSet()) { it.period.id }
            val waiting = open.filter { it.id !in asked }.groupBy { it.planId }
            val (active, paused) = plans.partition { it.isActive }
            return RecurringOverview(
                questions = questions.sortedWith(compareBy({ it.period.dueDate }, { it.plan.name })),
                upcoming =
                    active
                        .map { upcoming(it, waiting[it.id]?.minByOrNull { period -> period.dueDate }, accounts) }
                        .sortedWith(compareBy({ it.dueDate }, { it.plan.name })),
                paused = paused.sortedBy { it.name }.map { PlanItem(it, null, PlanItemState.PAUSED) },
            )
        }

        // [period] is the plan's earliest open period that is not asked yet, if it has one.
        private fun upcoming(
            plan: RecurringPlan,
            period: RecurringPeriod?,
            accounts: Map<String, Account>,
        ): PlanItem {
            // The open periods of an unusable plan can be years old: they wait, and are not its next date.
            val dueDate = period?.takeIf { plan.isUsable(accounts) }?.dueDate ?: plan.nextDueDate
            val isWritten = period?.let { willWrite(plan, it, accounts) } ?: plan.writesOn(dueDate, accounts)
            val bankAccount = plan.trackedAccount(accounts)
            val state =
                when {
                    !plan.isUsable(accounts) -> PlanItemState.ACCOUNT_UNUSABLE
                    bankAccount != null -> PlanItemState.WAITING_FOR_BANK
                    isWritten -> PlanItemState.WILL_WRITE
                    else -> PlanItemState.WILL_ASK
                }
            return PlanItem(plan, dueDate, state, bankAccount)
        }
    }
