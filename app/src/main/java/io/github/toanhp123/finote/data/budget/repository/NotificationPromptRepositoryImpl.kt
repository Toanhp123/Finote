package io.github.toanhp123.finote.data.budget.repository

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import io.github.toanhp123.finote.domain.budget.repository.NotificationPromptRepository
import javax.inject.Inject

private const val PREFS_NAME = "budget_prompt"

/** One boolean per topic in SharedPreferences, like `SetupRepositoryImpl`. */
class NotificationPromptRepositoryImpl
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : NotificationPromptRepository {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun wasAsked(topic: PromptTopic): Boolean = prefs.getBoolean(topic.key, false)

        override fun markAsked(topic: PromptTopic) = prefs.edit { putBoolean(topic.key, true) }

        // The budget key keeps its stored name, so a user who was asked is not asked again.
        private val PromptTopic.key
            get() =
                when (this) {
                    PromptTopic.BUDGET -> "asked"
                    PromptTopic.RECURRING -> "asked_recurring"
                }
    }
