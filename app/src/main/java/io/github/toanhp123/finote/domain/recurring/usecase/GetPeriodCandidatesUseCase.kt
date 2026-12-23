package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.CANDIDATE_MARGIN_DAYS
import io.github.toanhp123.finote.domain.recurring.service.periodCandidates
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

class GetPeriodCandidatesUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val clock: Clock,
    ) {
        /** Rows of the ledger that may be the payment of this period; none when it is not open. */
        suspend operator fun invoke(periodId: String): List<PeriodCandidate> {
            val period = repository.getPeriod(periodId)?.takeIf { it.status == PeriodStatus.OPEN }
            val plan = period?.let { repository.getPlan(it.planId) } ?: return emptyList()
            return repository.candidates(plan, period, accounts.byId(listOf(plan)), clock.zone)
        }
    }

/** [periodCandidates] with its reads, and with the one rule that needs a read of its own. */
internal suspend fun RecurringRepository.candidates(
    plan: RecurringPlan,
    period: RecurringPeriod,
    accounts: Map<String, Account>,
    zone: ZoneId,
): List<PeriodCandidate> {
    val rows =
        getRows(
            accountIds = plan.accountIds,
            from = period.dueDate.minusDays(CANDIDATE_MARGIN_DAYS).startMillis(zone),
            until = period.dueDate.plusDays(CANDIDATE_MARGIN_DAYS + 1).startMillis(zone),
        )
    val periods = getPeriods(plan.id) + getPeriodsPaidBy(rows.mapTo(HashSet()) { it.id })
    return periodCandidates(plan, period, periods, rows, accounts, zone).map {
        // A correction is a plain plus or minus: made after the row, it may already include the money a transfer adds.
        val isCounted =
            it.action == CandidateAction.CONVERT &&
                hasAdjustmentAfter(setOfNotNull(plan.toAccountId), it.transaction.timestamp)
        if (isCounted) it.copy(action = CandidateAction.NOTE) else it
    }
}
