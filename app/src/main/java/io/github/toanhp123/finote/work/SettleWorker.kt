package io.github.toanhp123.finote.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.toanhp123.finote.domain.notification.usecase.ReparseAfterRuleUpgradeUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SettlePendingLogsUseCase
import kotlinx.coroutines.CancellationException

/**
 * Settles the `PENDING` logs once. Retries (linear backoff) while logs remain, so a skipped log gets another run.
 * After a system rule upgrade it first reads the failed logs again.
 */
@HiltWorker
class SettleWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val reparseAfterUpgrade: ReparseAfterRuleUpgradeUseCase,
        private val settle: SettlePendingLogsUseCase,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // Before settle: the run that the reparse asks for is dropped while this one works (KEEP).
            try {
                reparseAfterUpgrade()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The next run reparses again. Settling must not wait for it.
            }
            return try {
                if (settle()) Result.retry() else Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Result.retry()
            }
        }
    }
