package io.github.toanhp123.finote.domain.recurring

import io.github.toanhp123.finote.domain.recurring.model.RecurringReminder
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier

/** [events] keeps the order of the calls, as "notify <planId>" and "cancel <planId>". */
class FakeRecurringNotifier : RecurringNotifier {
    var isOn = true
    val sent = mutableListOf<RecurringReminder>()
    val cancelled = mutableListOf<String>()
    val events = mutableListOf<String>()

    /** When set, [isEnabled] throws it: a platform call that breaks. */
    var failure: RuntimeException? = null

    override fun isEnabled(): Boolean = failure?.let { throw it } ?: isOn

    override fun notify(reminder: RecurringReminder) {
        sent += reminder
        events += "notify ${reminder.planId}"
    }

    override fun cancel(planId: String) {
        cancelled += planId
        events += "cancel $planId"
    }
}
