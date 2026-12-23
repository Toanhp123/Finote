package io.github.toanhp123.finote.domain.account.usecase

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
import io.github.toanhp123.finote.domain.common.balanceCutoff
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject

class RefreshBalancesUseCase
    @Inject
    constructor(
        private val accounts: AccountRepository,
        private val cutoffs: BalanceCutoffRepository,
        private val clock: Clock,
    ) {
        /**
         * Rebuilds the accounts with a row between the stored cutoff and today's, in either direction, so a dated row
         * starts to count on its day and stops when the clock goes back. An account that cannot be computed is skipped.
         * Runs one at a time in the whole process. Throws `StorageException`; the stored cutoff then stays.
         */
        suspend operator fun invoke() = lock.withLock { refresh() }

        private suspend fun refresh() {
            // Read once: midnight can pass during the run.
            val cutoff = clock.balanceCutoff()
            // Nothing stored: every row was counted until now.
            val previous = cutoffs.getCutoff() ?: Long.MAX_VALUE
            if (cutoff == previous) return
            accounts
                .getAccountIdsWithRowsBetween(minOf(previous, cutoff), maxOf(previous, cutoff))
                .forEach { rebuild(it) }
            cutoffs.setCutoff(cutoff)
        }

        private suspend fun rebuild(id: String) {
            try {
                accounts.rebuildBalance(id)
            } catch (_: ArithmeticException) {
                // Overflow: this account keeps its old balance, the others still run.
            } catch (_: IllegalArgumentException) {
                // Month cap: same.
            }
        }

        private companion object {
            val lock = Mutex()
        }
    }
