package io.github.toanhp123.finote.data.budget.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationPromptRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("budget_prompt", Context.MODE_PRIVATE)
    private val prompt = NotificationPromptRepositoryImpl(context)

    @Test
    fun `a user asked for budgets before is not asked again, but is asked for bills`() {
        prefs.edit().putBoolean("asked", true).commit()

        assertTrue(prompt.wasAsked(PromptTopic.BUDGET))
        assertFalse(prompt.wasAsked(PromptTopic.RECURRING))
    }

    @Test
    fun `each topic is marked under its own key`() {
        prompt.markAsked(PromptTopic.RECURRING)

        assertTrue(prefs.getBoolean("asked_recurring", false))
        assertFalse(prompt.wasAsked(PromptTopic.BUDGET))
    }
}
