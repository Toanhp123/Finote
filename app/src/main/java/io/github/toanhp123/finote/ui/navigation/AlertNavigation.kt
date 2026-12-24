package io.github.toanhp123.finote.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_BUDGET
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_RECURRING
import io.github.toanhp123.finote.ui.common.notification.OpenTabRequest

/**
 * Opens the screen of [target] for a tap on an alert: the [Budget] tab, or [RecurringSettings] above [Settings].
 * Nothing for another [target] (any app can send one), during onboarding setup or when the screen is already on top;
 * otherwise the stack is replaced, which also closes a sheet or report list above it. Returns true when it was.
 * Its own file: NavBackStack.kt is at the detekt function limit and FinoteNavHost.kt at the line limit.
 */
fun openTabFromAlert(
    backStack: MutableList<NavKey>,
    target: String,
): Boolean {
    val destination =
        when (target) {
            OPEN_TAB_BUDGET -> backStackFor(Budget)
            OPEN_TAB_RECURRING -> backStackFor(Settings) + RecurringSettings
            else -> null
        }
    val isDuringSetup = backStack.firstOrNull() == Setup(isFromOnboarding = true)
    val isReplaced = destination != null && !isDuringSetup && backStack.lastOrNull() != destination.last()
    if (isReplaced) {
        backStack.clear()
        backStack.addAll(destination)
    }
    return isReplaced
}

/**
 * Follows each tap on an alert. [onReplace] runs when the alert changed the page, so the host can close what belonged
 * to the old one. The activity sends a new [request] for each tap, and none after it is recreated.
 */
@Composable
fun OpenTabFromAlertEffect(
    request: OpenTabRequest?,
    backStack: NavBackStack<NavKey>,
    onReplace: () -> Unit,
) {
    val replace by rememberUpdatedState(onReplace)
    LaunchedEffect(request) {
        if (request != null && openTabFromAlert(backStack, request.target)) replace()
    }
}
