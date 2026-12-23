package io.github.toanhp123.finote.ui.common.notification

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Intent extra that asks the app to open a tab. It lives here because `ui/common` may not import `ui/navigation`. */
const val EXTRA_OPEN_TAB = "open_tab"
const val OPEN_TAB_BUDGET = "budget"
const val OPEN_TAB_RECURRING = "recurring"

internal const val BUDGET_CHANNEL_ID = "budget"
internal const val RECURRING_CHANNEL_ID = "recurring"

/** Whether a budget alert can show: notifications are on and the budget channel (once created) is not turned off. */
fun areBudgetAlertsEnabled(context: Context): Boolean = isChannelEnabled(context, BUDGET_CHANNEL_ID)

/** The same for recurring reminders and their channel. */
fun areRecurringRemindersEnabled(context: Context): Boolean = isChannelEnabled(context, RECURRING_CHANNEL_ID)

/** Opens the system notification settings of this app. */
fun openAppNotificationSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
}
