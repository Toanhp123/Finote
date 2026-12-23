package io.github.toanhp123.finote.domain.recurring.model

import java.time.LocalDate

/** One notification about a plan. It never holds an amount. */
data class RecurringReminder(
    val planId: String,
    val planName: String,
    val dueDate: LocalDate,
    val kind: ReminderKind,
) {
    // The name must never reach a log or crash report.
    override fun toString() = "RecurringReminder(planId=$planId, dueDate=$dueDate, kind=$kind)"
}

/** In rising priority: when a plan has both, only [NEEDS_ANSWER] is sent. */
enum class ReminderKind { UPCOMING, NEEDS_ANSWER }
