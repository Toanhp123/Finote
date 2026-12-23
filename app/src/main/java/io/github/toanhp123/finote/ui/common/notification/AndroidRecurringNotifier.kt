package io.github.toanhp123.finote.ui.common.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.RecurringReminder
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import javax.inject.Inject

/** One notification per plan: the plan id is its tag. */
class AndroidRecurringNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : RecurringNotifier {
        override fun isEnabled(): Boolean = areRecurringRemindersEnabled(context) && hasPostPermission(context)

        override fun notify(reminder: RecurringReminder) {
            val res = localizedResources(context)
            val channelName = res.getString(R.string.recurring_channel)
            NotificationManagerCompat
                .from(context)
                .createNotificationChannel(
                    NotificationChannel(RECURRING_CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_DEFAULT),
                )
            if (!isEnabled()) return
            val text =
                when (reminder.kind) {
                    ReminderKind.UPCOMING -> R.string.recurring_upcoming_text
                    ReminderKind.NEEDS_ANSWER -> R.string.recurring_needs_answer_text
                }
            val day = formatMonthDay(reminder.dueDate, res.configuration.locales[0])
            val publicVersion =
                NotificationCompat
                    .Builder(context, RECURRING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_payments)
                    .setContentTitle(channelName)
                    .build()
            val notification =
                NotificationCompat
                    .Builder(context, RECURRING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_payments)
                    .setContentTitle(channelName)
                    .setContentText(res.getString(text, reminder.planName, day))
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicVersion)
                    .setContentIntent(openTabIntent(context, OPEN_TAB_RECURRING, OPEN_TAB_RECURRING.hashCode()))
                    .setAutoCancel(true)
                    .build()
            postNotification(context, tag = reminder.planId, id = NOTIFICATION_ID, notification = notification)
        }

        override fun cancel(planId: String) {
            NotificationManagerCompat.from(context).cancel(planId, NOTIFICATION_ID)
        }

        private companion object {
            const val NOTIFICATION_ID = 0
        }
    }
