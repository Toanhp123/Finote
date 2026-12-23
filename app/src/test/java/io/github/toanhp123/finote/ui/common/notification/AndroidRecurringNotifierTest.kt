package io.github.toanhp123.finote.ui.common.notification

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.recurring.model.RecurringReminder
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class AndroidRecurringNotifierTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val notifier = AndroidRecurringNotifier(app)

    private fun reminder(
        planId: String = "p1",
        kind: ReminderKind = ReminderKind.UPCOMING,
    ) = RecurringReminder(planId, "Netflix", LocalDate.of(2026, 12, 25), kind)

    private fun posted(): List<Notification> = shadowOf(manager).allNotifications

    private fun Notification.text(key: String = Notification.EXTRA_TEXT) = extras.getCharSequence(key)?.toString()

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun resetLocale() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
    }

    @Test
    fun `posts the plan name and the day on the recurring channel`() {
        notifier.notify(reminder())

        val notification = posted().single()
        assertEquals("recurring", notification.channelId)
        assertEquals("Recurring plans", notification.text(Notification.EXTRA_TITLE))
        assertEquals("Netflix is due on 12/25", notification.text())
    }

    @Test
    fun `a question says it needs confirming`() {
        notifier.notify(reminder(kind = ReminderKind.NEEDS_ANSWER))

        assertEquals("Netflix, due on 12/25, needs confirming", posted().single().text())
    }

    // Below API 33 the app locale is a static the notifier reads; above it needs a live activity.
    @Test
    @Config(sdk = [32])
    fun `texts follow the app language`() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("vi"))

        notifier.notify(reminder())
        notifier.notify(reminder(planId = "p2", kind = ReminderKind.NEEDS_ANSWER))

        assertEquals(
            setOf("Netflix đến hạn ngày 25/12", "Netflix đến hạn ngày 25/12 cần xác nhận"),
            posted().map { it.text() }.toSet(),
        )
    }

    @Test
    fun `no digit beyond the day is in the title or text`() {
        notifier.notify(reminder())

        val notification = posted().single()
        val shown = notification.text(Notification.EXTRA_TITLE) + notification.text()!!.replace("12/25", "")
        assertTrue(shown, shown.none { it.isDigit() })
    }

    @Test
    fun `one plan posts one notification`() {
        notifier.notify(reminder())
        notifier.notify(reminder(kind = ReminderKind.NEEDS_ANSWER))

        assertEquals("Netflix, due on 12/25, needs confirming", posted().single().text())
    }

    @Test
    fun `two plans post two notifications`() {
        notifier.notify(reminder())
        notifier.notify(reminder(planId = "p2"))

        assertEquals(2, posted().size)
    }

    @Test
    fun `lock screen shows the channel name only`() {
        notifier.notify(reminder())

        val notification = posted().single()
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        val public = notification.publicVersion
        assertEquals("Recurring plans", public.text(Notification.EXTRA_TITLE))
        assertNull(public.text())
    }

    @Test
    fun `tap opens the app at Recurring`() {
        notifier.notify(reminder())

        val intent: Intent = shadowOf(posted().single().contentIntent).savedIntent
        assertEquals(OPEN_TAB_RECURRING, intent.getStringExtra(EXTRA_OPEN_TAB))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
    }

    @Test
    fun `cancel removes it`() {
        notifier.notify(reminder())
        notifier.notify(reminder(planId = "p2"))

        notifier.cancel("p1")

        assertEquals(1, posted().size)
    }

    @Test
    fun `is enabled with the permission and the channel on`() {
        assertTrue(notifier.isEnabled())
    }

    @Test
    fun `isEnabled is false without the permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertFalse(notifier.isEnabled())
    }

    @Test
    fun `isEnabled is false with the channel off`() {
        manager.createNotificationChannel(
            NotificationChannel("recurring", "Recurring plans", NotificationManager.IMPORTANCE_NONE),
        )

        assertFalse(notifier.isEnabled())
    }

    @Test
    fun `nothing is posted when the channel is off`() {
        manager.createNotificationChannel(
            NotificationChannel("recurring", "Recurring plans", NotificationManager.IMPORTANCE_NONE),
        )

        notifier.notify(reminder())

        assertTrue(posted().isEmpty())
    }

    @Test
    fun `nothing is posted without the permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notifier.notify(reminder())

        assertTrue(posted().isEmpty())
    }
}
