package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.common.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class PurgeTrashUseCaseTest {
    private val clock = MutableClock(Instant.parse("2026-12-23T08:00:00Z"))
    private val trash = FakeTrashRepository()
    private val start = FakeTrashStartRepository()
    private val purge = PurgeTrashUseCase(trash, start, clock)
    private val dayZero = clock.millis()

    private suspend fun purgeAt(millis: Long) {
        clock.now = Instant.ofEpochMilli(millis)
        purge()
    }

    @Test
    fun `the first run stores the start and purges nothing`() =
        runTest {
            purge()

            assertEquals(dayZero, start.stored)
            assertEquals(emptyList<Long>(), trash.purged)
        }

    @Test
    fun `an item goes at exactly 30 days`() =
        runTest {
            start.stored = dayZero

            purgeAt(dayZero + MONTH)

            // The cutoff is the deletion time of an item deleted at day zero: the item itself is included.
            assertEquals(listOf(dayZero), trash.purged)
        }

    @Test
    fun `one millisecond before nothing goes`() =
        runTest {
            start.stored = dayZero

            purgeAt(dayZero + MONTH - 1)

            assertEquals(emptyList<Long>(), trash.purged)
        }

    @Test
    fun `an old item gets 30 days from the start`() =
        runTest {
            // Deleted 90 days before the first run.
            purge()
            purgeAt(dayZero + MONTH - 1)
            assertEquals(emptyList<Long>(), trash.purged)

            purgeAt(dayZero + MONTH)

            assertEquals(listOf(dayZero), trash.purged)
            assertEquals(dayZero, start.stored)
        }

    @Test
    fun `a clock before the start purges nothing`() =
        runTest {
            start.stored = dayZero

            purgeAt(dayZero - 12 * MONTH)

            assertEquals(emptyList<Long>(), trash.purged)
            assertEquals(dayZero, start.stored)
        }

    private companion object {
        val MONTH = Duration.ofDays(30).toMillis()
    }
}
