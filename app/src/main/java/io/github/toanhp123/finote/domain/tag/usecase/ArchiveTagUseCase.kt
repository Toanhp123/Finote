package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import java.time.Clock
import javax.inject.Inject

class ArchiveTagUseCase
    @Inject
    constructor(
        private val repository: TagRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /** Archives or restores a tag. Its transactions keep it. [TagError.NotFound] when missing or soft-deleted. */
        suspend operator fun invoke(
            id: String,
            isArchived: Boolean,
        ): Outcome<Unit, TagError> {
            val now = clock.millis()
            return tx.write {
                val tag = repository.getTag(id)?.takeIf { it.deletedAt == null }
                if (tag == null) {
                    Outcome.Err(TagError.NotFound)
                } else {
                    repository.update(tag.copy(isArchived = isArchived, updatedAt = now))
                    Outcome.Ok(Unit)
                }
            }
        }
    }
