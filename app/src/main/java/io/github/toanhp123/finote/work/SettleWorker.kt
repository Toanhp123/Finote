package io.github.toanhp123.finote.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseAfterRuleUpgradeUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SettlePendingLogsUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import kotlinx.coroutines.CancellationException

/**
 * Settles the `PENDING` logs. Retries (linear backoff) while logs remain, so a skipped log gets another run.
 * Before that it refreshes the balances, so a booking normally runs with the stored cutoff (a failed refresh is left
 * to the next run), and after a system rule upgrade it reads the failed logs again. After settling it syncs the
 * recurring plans, so a period turns paid soon after its notification; a failed sync never changes the result. A run
 * about to succeed settles once more, for what arrived during the sync.
 */
@HiltWorker
class SettleWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val refreshBalances: RefreshBalancesUseCase,
        private val reparseAfterUpgrade: ReparseAfterRuleUpgradeUseCase,
        private val settle: SettlePendingLogsUseCase,
        private val syncRecurring: SyncRecurringUseCase,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            bestEffort { refreshBalances() }
            // Before settle: the run that the reparse asks for is dropped while this one works (KEEP).
            bestEffort { reparseAfterUpgrade() }
            val result = settleOnce()
            bestEffort { syncRecurring() }
            // A log captured during the sync got no run of its own: KEEP drops the request while this one works.
            return if (result == Result.success()) settleOnce() else result
        }

        private suspend fun settleOnce(): Result =
            try {
                if (settle()) Result.retry() else Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Result.retry()
            }

        /** A step the settling does not depend on: a failed one is left to the next run. */
        private suspend fun bestEffort(step: suspend () -> Unit) {
            try {
                step()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The next run does it again.
            }
        }
    }
