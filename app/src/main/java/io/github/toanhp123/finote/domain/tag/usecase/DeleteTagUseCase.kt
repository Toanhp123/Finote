package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import java.time.Clock
import javax.inject.Inject

class DeleteTagUseCase
    @Inject
    constructor(
        private val repository: TagRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * Soft-deletes the tag. The cross-refs stay. A tag that is already deleted is [Outcome.Ok] and nothing is
         * written. [TagError.NotFound] when the tag does not exist.
         */
        suspend operator fun invoke(id: String): Outcome<Unit, TagError> {
            val now = clock.millis()
            return tx.write {
                val tag = repository.getTag(id)
                when {
                    tag == null -> {
                        Outcome.Err(TagError.NotFound)
                    }

                    tag.deletedAt != null -> {
                        Outcome.Ok(Unit)
                    }

                    else -> {
                        repository.update(tag.copy(deletedAt = now, updatedAt = now))
                        Outcome.Ok(Unit)
                    }
                }
            }
        }
    }
