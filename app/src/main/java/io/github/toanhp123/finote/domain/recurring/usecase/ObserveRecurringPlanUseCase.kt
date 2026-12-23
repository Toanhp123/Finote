package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

private const val SHOWN_PERIODS = 12

class ObserveRecurringPlanUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val ledger: TransactionRepository,
    ) {
        /** The plan with [id] and its last periods; null once there is no such plan. */
        operator fun invoke(id: String): Flow<RecurringPlanDetail?> =
            combine(
                repository.observePlans(),
                repository.observePeriods(),
            ) { plans, periods ->
                plans.find { it.id == id }?.let { plan ->
                    val shown =
                        periods
                            .filter { it.planId == id }
                            .sortedByDescending { it.dueDate }
                            .take(SHOWN_PERIODS)
                    RecurringPlanDetail(plan, shown, unlinkable(shown))
                }
            }

        private suspend fun unlinkable(periods: List<RecurringPeriod>): Set<String> =
            periods
                .filter { period ->
                    period.status == PeriodStatus.PAID &&
                        period.transactionId?.let { ledger.getTransaction(it) }?.source != TransactionSource.RECURRING
                }.mapTo(HashSet()) { it.id }
    }
