package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.trash.model.AccountStart
import io.github.toanhp123.finote.domain.trash.model.DeleteReceipt
import io.github.toanhp123.finote.domain.trash.model.UndoableDelete
import javax.inject.Inject

class DeleteWithUndoUseCase
    @Inject
    constructor(
        private val deleteTransaction: DeleteTransactionUseCase,
        private val transactions: TransactionRepository,
        private val accounts: AccountRepository,
        private val categories: CategoryRepository,
        private val recurring: RecurringRepository,
        private val tx: TransactionRunner,
    ) {
        /** Soft delete that returns what `UndoDeleteUseCase` needs. Ok(null): the row was already deleted. */
        suspend operator fun invoke(id: String): Outcome<UndoableDelete?, TransactionError> =
            tx.write {
                val row = transactions.getTransaction(id)
                when {
                    row == null -> Outcome.Err(TransactionError.NotFound)
                    row.deletedAt != null -> Outcome.Ok(null)
                    else -> delete(row)
                }
            }

        // Every read comes before the delete, so a failed one deletes nothing.
        private suspend fun delete(row: Transaction): Outcome<UndoableDelete, TransactionError> {
            val starts = listOfNotNull(row.accountId, row.toAccountId).associateWith { startOf(it) }
            val periods = recurring.getPeriodsPaidBy(setOf(row.id))
            val category = row.categoryId?.let { categories.getCategory(it) }?.takeIf { it.deletedAt == null }
            return when (val result = deleteTransaction(row.id)) {
                is Outcome.Err -> {
                    result
                }

                is Outcome.Ok -> {
                    val deletedAt = checkNotNull(transactions.getTransaction(row.id)?.deletedAt)
                    Outcome.Ok(UndoableDelete(DeleteReceipt(row, deletedAt, starts, periods), category))
                }
            }
        }

        private suspend fun startOf(accountId: String): AccountStart {
            val account = checkNotNull(accounts.getAccount(accountId))
            return AccountStart(account.initialBalance, account.isInitialized)
        }
    }
