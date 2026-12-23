package io.github.toanhp123.finote.domain.recurring.port

/** Schedules the daily background pass. */
interface RecurringScheduler {
    /** Keeps the pass scheduled; a schedule already there stays. */
    fun enable()

    fun disable()
}
