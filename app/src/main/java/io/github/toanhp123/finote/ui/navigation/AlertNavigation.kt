package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_BUDGET
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_RECURRING

/**
 * Opens the screen of [target] for a tap on an alert: the [Budget] tab, or [RecurringSettings] above [Settings].
 * Nothing for another [target] (any app can send one), during onboarding setup or when the screen is already on top;
 * otherwise the stack is replaced, which also closes a sheet or report list above it.
 * Its own file: NavBackStack.kt is at the detekt function limit and FinoteNavHost.kt at the line limit.
 */
fun openTabFromAlert(
    backStack: MutableList<NavKey>,
    target: String,
) {
    val destination =
        when (target) {
            OPEN_TAB_BUDGET -> backStackFor(Budget)
            OPEN_TAB_RECURRING -> backStackFor(Settings) + RecurringSettings
            else -> return
        }
    val isDuringSetup = backStack.firstOrNull() == Setup(isFromOnboarding = true)
    if (isDuringSetup || backStack.lastOrNull() == destination.last()) return
    backStack.clear()
    backStack.addAll(destination)
}
