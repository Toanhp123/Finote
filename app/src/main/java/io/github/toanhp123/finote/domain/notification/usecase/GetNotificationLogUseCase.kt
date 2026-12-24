package io.github.toanhp123.finote.domain.notification.usecase

import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.repository.UserKeywordRepository
import javax.inject.Inject

class GetNotificationLogUseCase
    @Inject
    constructor(
        private val repository: UserKeywordRepository,
    ) {
        suspend operator fun invoke(id: String): NotificationLog? = repository.getLog(id)
    }
