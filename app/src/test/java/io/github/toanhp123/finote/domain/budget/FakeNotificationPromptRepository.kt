package io.github.toanhp123.finote.domain.budget

import io.github.toanhp123.finote.domain.budget.model.PromptTopic
import io.github.toanhp123.finote.domain.budget.repository.NotificationPromptRepository

class FakeNotificationPromptRepository : NotificationPromptRepository {
    val asked = mutableSetOf<PromptTopic>()

    override fun wasAsked(topic: PromptTopic): Boolean = topic in asked

    override fun markAsked(topic: PromptTopic) {
        asked += topic
    }
}
