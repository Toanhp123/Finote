package io.github.toanhp123.finote.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.domain.recurring.port.RecurringScheduler
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkRecurringScheduler
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val clock: Clock,
    ) : RecurringScheduler {
        private val workManager by lazy { WorkManager.getInstance(context) }

        override fun enable() {
            val request = daily().setInitialDelay(millisToNextRun(), TimeUnit.MILLISECONDS).build()
            workManager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        override fun disable() {
            workManager.cancelUniqueWork(NAME)
        }

        /**
         * Sets the next run of the work [workId] to the next local [FIRST_RUN]. A periodic work counts from the end of
         * its last run, so a run that Doze delayed would move all later ones. Only for the worker, after its pass.
         */
        fun reanchor(workId: UUID) {
            val next = clock.millis() + millisToNextRun()
            // By id, not enqueueUniquePeriodicWork(UPDATE): that one enqueues again a work the pass just cancelled.
            workManager.updateWork(daily().setId(workId).setNextScheduleTimeOverride(next).build())
        }

        private fun daily() = PeriodicWorkRequestBuilder<RecurringWorker>(PERIOD_HOURS, TimeUnit.HOURS)

        /** To the next local [FIRST_RUN]; a full day when it is that time now. */
        private fun millisToNextRun(): Long {
            val now = ZonedDateTime.now(clock)
            val today = now.with(FIRST_RUN)
            val next = if (today.isAfter(now)) today else today.plusDays(1)
            return Duration.between(now, next).toMillis()
        }

        private companion object {
            const val NAME = "recurring-daily"
            const val PERIOD_HOURS = 24L
            val FIRST_RUN: LocalTime = LocalTime.of(9, 0)
        }
    }
