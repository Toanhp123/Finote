package io.github.toanhp123.finote.domain.budget.repository

import io.github.toanhp123.finote.domain.budget.model.PromptTopic

/**
 * Whether the app has asked for the notification permission after the first save of a budget or a recurring plan.
 * Read at once, no flow.
 */
interface NotificationPromptRepository {
    fun wasAsked(topic: PromptTopic): Boolean

    fun markAsked(topic: PromptTopic)
}
