package io.github.toanhp123.finote.domain.recurring.port

import io.github.toanhp123.finote.domain.recurring.model.RecurringReminder

/** Posts recurring reminders, one notification per plan. */
interface RecurringNotifier {
    /** False when the permission or the channel is off. No reminder is marked as sent then. */
    fun isEnabled(): Boolean

    /** Replaces an older notification of the same plan. */
    fun notify(reminder: RecurringReminder)

    fun cancel(planId: String)
}
