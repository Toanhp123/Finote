package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.localDate
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.UpdateTransactionUseCase
import java.time.Clock
import javax.inject.Inject

class LinkPeriodUseCase
    @Inject
    constructor(
        private val repository: RecurringRepository,
        private val accounts: AccountRepository,
        private val updateTransaction: UpdateTransactionUseCase,
        private val tx: TransactionRunner,
        private val clock: Clock,
        private val sync: SyncRecurringUseCase,
    ) {
        /**
         * "This is it": pays an open period with a ledger row that is still a candidate for it. A row matched to the
         * next period moves, and a bank expense that is half of a transfer plan becomes the transfer.
         */
        suspend operator fun invoke(
            periodId: String,
            transactionId: String,
        ): Outcome<Unit, RecurringError> {
            val result =
                tx.write {
                    when (val found = repository.getOpenPeriod(periodId)) {
                        is Outcome.Err -> found
                        is Outcome.Ok -> link(found.value, transactionId)
                    }
                }
            if (result is Outcome.Ok) sync.syncAfterCommit()
            return result
        }

        private suspend fun link(
            period: RecurringPeriod,
            transactionId: String,
        ): Outcome<Unit, RecurringError> {
            val plan = checkNotNull(repository.getPlan(period.planId))
            val candidate =
                repository
                    .candidates(plan, period, accounts.byId(listOf(plan)), clock.zone)
                    .find { it.transaction.id == transactionId }
            val refusal =
                when (candidate?.action) {
                    null, CandidateAction.NOTE -> RecurringError.PeriodChanged
                    CandidateAction.LINK -> null
                    CandidateAction.CONVERT -> convert(candidate.transaction, plan)
                }
            if (refusal != null) return Outcome.Err(refusal)
            move(transactionId, period)
            return Outcome.Ok(Unit)
        }

        // The account and the day stay, so the row keeps the balance its bank printed.
        private suspend fun convert(
            row: Transaction,
            plan: RecurringPlan,
        ): RecurringError? {
            val fields =
                TransactionFields(
                    amount = row.amount,
                    feeAmount = row.feeAmount,
                    type = TransactionType.TRANSFER,
                    accountId = row.accountId,
                    toAccountId = plan.toAccountId,
                    categoryId = null,
                )
            val edit =
                TransactionEdit(
                    fields = fields,
                    date = row.localDate(clock.zone),
                    note = row.note,
                    isExcludedFromAnalytics = row.isExcludedFromAnalytics,
                    reimbursementStatus = row.reimbursementStatus,
                )
            val result = updateTransaction(row.id, edit)
            return if (result is Outcome.Err) RecurringError.Ledger(result.error) else null
        }

        /** The period that held the row is a normal open one again. One row pays one period, so it lets go first. */
        private suspend fun move(
            transactionId: String,
            period: RecurringPeriod,
        ) {
            val now = clock.millis()
            repository.getPeriodOfTransaction(transactionId)?.let {
                repository.updatePeriod(it.copy(status = PeriodStatus.OPEN, transactionId = null, updatedAt = now))
            }
            repository.pay(period, transactionId, now)
        }
    }
