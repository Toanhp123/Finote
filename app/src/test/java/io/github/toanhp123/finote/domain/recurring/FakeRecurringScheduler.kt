package io.github.toanhp123.finote.domain.recurring

import io.github.toanhp123.finote.domain.recurring.port.RecurringScheduler

/** [isEnabled] is null until the first call. */
class FakeRecurringScheduler : RecurringScheduler {
    var isEnabled: Boolean? = null
        private set

    override fun enable() {
        isEnabled = true
    }

    override fun disable() {
        isEnabled = false
    }
}
