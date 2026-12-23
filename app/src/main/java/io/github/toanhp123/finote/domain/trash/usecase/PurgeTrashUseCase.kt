package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import io.github.toanhp123.finote.domain.trash.repository.TrashStartRepository
import io.github.toanhp123.finote.domain.trash.service.TRASH_DAYS
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

class PurgeTrashUseCase
    @Inject
    constructor(
        private val repository: TrashRepository,
        private val trashStart: TrashStartRepository,
        private val clock: Clock,
    ) {
        /**
         * Purges the items that are due: `max(deletedAt, start) + 30 days <= now`. The first run only stores the
         * start, so items deleted before it can be seen for 30 days.
         */
        suspend operator fun invoke() {
            val now = clock.millis()
            val start = trashStart.getStart()
            if (start == null) {
                trashStart.setStart(now)
                return
            }
            val cutoff = now - Duration.ofDays(TRASH_DAYS).toMillis()
            if (cutoff >= start) repository.purge(cutoff)
        }
    }
