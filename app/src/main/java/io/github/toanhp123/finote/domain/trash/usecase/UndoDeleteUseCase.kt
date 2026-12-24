package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.service.hasSameRoute
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.refitRefunds
import io.github.toanhp123.finote.domain.trash.error.UndoError
import io.github.toanhp123.finote.domain.trash.model.AccountStart
import io.github.toanhp123.finote.domain.trash.model.DeleteReceipt
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import io.github.toanhp123.finote.domain.trash.service.correctionWarnings
import io.github.toanhp123.finote.domain.trash.service.isPaidInsteadOf
import java.time.Clock
import javax.inject.Inject

class UndoDeleteUseCase
    @Inject
    constructor(
        private val transactions: TransactionRepository,
        private val accounts: AccountRepository,
        private val recurring: RecurringRepository,
        private val trash: TrashRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Gives the row of [receipt] back exactly as it was, or writes nothing and says why. A row that is live again
         * is Ok and is left alone.
         */
        suspend operator fun invoke(receipt: DeleteReceipt): Outcome<Unit, UndoError> =
            tx.write {
                val stored = transactions.getTransaction(receipt.row.id)
                val deleted = receipt.row.copy(deletedAt = receipt.deletedAt, updatedAt = receipt.deletedAt)
                when {
                    stored != null && stored.deletedAt == null -> Outcome.Ok(Unit)
                    stored != deleted || haveStartsMoved(receipt.starts) -> CHANGED
                    isCorrected(deleted, receipt.starts.keys) || isAnsweredElsewhere(receipt) -> CHANGED
                    else -> putBack(receipt)
                }
            }

        /** An account is gone, or its start was set or recomputed without the row. */
        private suspend fun haveStartsMoved(starts: Map<String, AccountStart>): Boolean =
            starts.any { (id, start) ->
                val account = accounts.getAccount(id)
                account == null ||
                    account.deletedAt != null ||
                    AccountStart(account.initialBalance, account.isInitialized) != start
            }

        private suspend fun isCorrected(
            deleted: Transaction,
            accountIds: Set<String>,
        ): Boolean {
            val adjustments = trash.getLiveAdjustments(accountIds)
            val merged = trash.getMergedInto(accountIds)
            return correctionWarnings(listOf(deleted), adjustments, merged, clock.zone).isNotEmpty()
        }

        /** A period the row paid, or could have paid, was answered without it. */
        private suspend fun isAnsweredElsewhere(receipt: DeleteReceipt): Boolean {
            val row = receipt.row
            val isTaken =
                receipt.periods.any {
                    val now = recurring.getPeriod(it.id)
                    now?.status == PeriodStatus.SKIPPED ||
                        (now?.status == PeriodStatus.PAID && now.transactionId != row.id)
                }
            val plans = recurring.getPlans().filter { it.hasSameRoute(row) && it.amount == row.amount }
            val periods = plans.flatMap { recurring.getPeriods(it.id) }
            return isTaken || isPaidInsteadOf(row, plans, periods, receipt.deletedAt, clock.zone)
        }

        private suspend fun putBack(receipt: DeleteReceipt): Outcome<Unit, UndoError> =
            try {
                // Old `updatedAt` included, so a bank row can still auto-pair. No cold start: the starts were checked.
                transactions.update(receipt.row)
                receipt.periods.forEach { payAgain(it) }
                if (refit(receipt.row) > 0) CHANGED else Outcome.Ok(Unit)
            } catch (_: ArithmeticException) {
                // An Err, so the runner rolls the writes back.
                Outcome.Err(UndoError.AMOUNT_OVERFLOW)
            }

        // Only a period that a sync reopened: one that is gone stays gone, one still paid by the row stays as stored.
        private suspend fun payAgain(period: RecurringPeriod) {
            if (recurring.getPeriod(period.id)?.status == PeriodStatus.OPEN) recurring.updatePeriod(period)
        }

        /** How many refunds no longer fit now that the row is live. */
        private suspend fun refit(row: Transaction): Int {
            // Only a refund has a refund link.
            val target = if (row.type == TransactionType.EXPENSE) row.id else row.refundForTransactionId
            return target?.let { transactions.refitRefunds(it, setOf(row.id), clock.millis()) } ?: 0
        }

        private companion object {
            val CHANGED = Outcome.Err(UndoError.CHANGED)
        }
    }
