package io.github.toanhp123.finote.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.toanhp123.finote.domain.common.MutableClock
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class WorkRecurringSchedulerTest {
    // Not UTC, so "nine o'clock" read in the wrong zone gives another delay.
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = MutableClock(local("08:59"), zone)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkRecurringScheduler

    private fun local(time: String) = LocalDateTime.parse("2026-12-10T$time").atZone(zone).toInstant()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        workManager = WorkManager.getInstance(context)
        scheduler = WorkRecurringScheduler(context, clock)
    }

    private fun infos() = workManager.getWorkInfosForUniqueWork("recurring-daily").get()

    private fun delayFrom(time: String): Long {
        clock.now = local(time)
        scheduler.disable()
        workManager.pruneWork()
        scheduler.enable()
        return infos().single { it.state == WorkInfo.State.ENQUEUED }.initialDelayMillis
    }

    @Test
    fun `first run at the next nine o'clock`() {
        assertEquals(TimeUnit.MINUTES.toMillis(1), delayFrom("08:59"))
        assertEquals(TimeUnit.HOURS.toMillis(24), delayFrom("09:00"))
        assertEquals(TimeUnit.MINUTES.toMillis(24 * 60 - 1), delayFrom("09:01"))
    }

    @Test
    fun `runs daily without constraints`() {
        scheduler.enable()

        val info = infos().single()
        assertEquals(TimeUnit.HOURS.toMillis(24), info.periodicityInfo?.repeatIntervalMillis)
        assertEquals(Constraints.NONE, info.constraints)
    }

    @Test
    fun `a second enable keeps the schedule`() {
        scheduler.enable()
        val first = infos().single()
        clock.now = local("15:00")

        scheduler.enable()

        val current = infos().single()
        assertEquals(first.id, current.id)
        assertEquals(TimeUnit.MINUTES.toMillis(1), current.initialDelayMillis)
    }

    @Test
    fun `disable cancels`() {
        scheduler.enable()

        scheduler.disable()

        assertEquals(WorkInfo.State.CANCELLED, infos().single().state)
    }
}
