package io.github.toanhp123.finote.ui.common.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.ConfigurationCompat

/** Below API 33 the application context ignores the per-app language, so apply it by hand. */
internal fun localizedResources(context: Context): Resources {
    val locales = AppCompatDelegate.getApplicationLocales()
    if (locales.isEmpty) return context.resources
    val config = Configuration(context.resources.configuration)
    ConfigurationCompat.setLocales(config, locales)
    return context.createConfigurationContext(config).resources
}

/** Notifications are on and the channel (once created) is not turned off. */
internal fun isChannelEnabled(
    context: Context,
    channelId: String,
): Boolean {
    val manager = NotificationManagerCompat.from(context)
    val channel = manager.getNotificationChannel(channelId)
    return manager.areNotificationsEnabled() && channel?.importance != NotificationManager.IMPORTANCE_NONE
}

/** The runtime permission; below 33 it does not exist. */
internal fun hasPostPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal fun postNotification(
    context: Context,
    tag: String?,
    id: Int,
    notification: Notification,
) {
    // Lint's MissingPermission needs this exact check around notify.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    ) {
        NotificationManagerCompat.from(context).notify(tag, id, notification)
    }
}

/** Opens the app and asks it for [target], see [EXTRA_OPEN_TAB]. */
internal fun openTabIntent(
    context: Context,
    target: String,
    requestCode: Int,
): PendingIntent {
    val launch =
        context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
    launch.putExtra(EXTRA_OPEN_TAB, target).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
    return PendingIntent.getActivity(
        context,
        requestCode,
        launch,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
