package io.github.toanhp123.finote.ui.common.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetAlert
import io.github.toanhp123.finote.domain.budget.port.BudgetNotifier
import io.github.toanhp123.finote.ui.common.format.displayName
import javax.inject.Inject

class AndroidBudgetNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BudgetNotifier {
        override fun notify(alert: BudgetAlert) {
            val res = localizedResources(context)
            val channelName = res.getString(R.string.budget_alert_channel)
            val manager = NotificationManagerCompat.from(context)
            manager.createNotificationChannel(
                NotificationChannel(BUDGET_CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_DEFAULT),
            )
            if (!areBudgetAlertsEnabled(context)) return
            val name =
                if (alert.categoryId == null) {
                    res.getString(R.string.budget_total_title)
                } else {
                    res.displayName(alert.categoryName.orEmpty(), alert.categoryNameKey)
                }
            val id = "${alert.month}|${alert.categoryId ?: "total"}".hashCode()
            val publicVersion =
                NotificationCompat
                    .Builder(context, BUDGET_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_pie_chart)
                    .setContentTitle(channelName)
                    .build()
            val notification =
                NotificationCompat
                    .Builder(context, BUDGET_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_pie_chart)
                    .setContentTitle(channelName)
                    .setContentText(res.getString(R.string.budget_alert_text, name, alert.mark))
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicVersion)
                    .setContentIntent(openTabIntent(context, OPEN_TAB_BUDGET, id))
                    .setAutoCancel(true)
                    .build()
            postNotification(context, tag = null, id = id, notification = notification)
        }
    }
