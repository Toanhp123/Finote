package io.github.toanhp123.finote.domain.account.usecase

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.service.AccountRules
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import java.time.Clock
import javax.inject.Inject

class SaveAccountUseCase
    @Inject
    constructor(
        private val repository: AccountRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Saves the display fields and, on a card, the statement and due days; links the bank app when the account has
         * none yet; sets a changed credit limit, which shifts the card readings; and, while the stored start is
         * provisional, fixes it to [startBalance] when that differs. A rename alone keeps a provisional account
         * provisional. Checks the name and the card fields, a set limit cannot be cleared; currency is not editable.
         * All in one write: an amount past the `Long` range saves nothing.
         */
        suspend operator fun invoke(
            account: Account,
            startBalance: Long?,
        ): Outcome<Unit, AccountError> {
            val now = clock.millis()
            return try {
                tx.write {
                    val old = repository.getAccount(account.id)
                    if (old == null || old.deletedAt != null) return@write Outcome.Err(AccountError.NotFound)
                    val error = AccountRules.checkUpdate(account) ?: AccountRules.checkCardUpdate(old, account)
                    if (error != null) return@write Outcome.Err(error)
                    repository.update(account.copy(updatedAt = now))
                    account.bankPackageName?.let { repository.setBankPackage(account.id, it, now) }
                    // Before the start: setInitialBalance locks it, and a locked start no longer follows the readings.
                    account.creditLimit
                        ?.takeIf { it != old.creditLimit }
                        ?.let { repository.setCreditLimit(account.id, it, now) }
                    if (!old.isInitialized && startBalance != null && startBalance != old.initialBalance) {
                        repository.setInitialBalance(account.id, startBalance, now)
                    }
                    Outcome.Ok(Unit)
                }
            } catch (_: ArithmeticException) {
                Outcome.Err(AccountError.AmountOverflow)
            }
        }
    }
