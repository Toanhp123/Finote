package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.tag.error.TagError
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.tag.service.TagRules
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

class SaveTagUseCase
    @Inject
    constructor(
        private val repository: TagRepository,
        private val tx: TransactionRunner,
        private val clock: Clock,
    ) {
        /**
         * A null [id] creates a tag, otherwise it renames or recolors that tag ([TagError.NotFound] when it is missing
         * or soft-deleted). The trimmed NFC name must be free among the other live tags.
         */
        suspend operator fun invoke(
            id: String?,
            name: String,
            color: Int,
        ): Outcome<Tag, TagError> {
            val now = clock.millis()
            val trimmed = TagRules.normalize(name)
            return tx.write {
                val old = id?.let { repository.getTag(it) }
                if (id != null && (old == null || old.deletedAt != null)) {
                    Outcome.Err(TagError.NotFound)
                } else {
                    val others = repository.getLiveTags().filter { it.id != id }.map { it.name }
                    val error = TagRules.checkName(trimmed, others)
                    if (error != null) {
                        Outcome.Err(error)
                    } else if (old == null) {
                        val fresh = Tag(UUID.randomUUID().toString(), trimmed, color, false, now, now, null)
                        repository.insert(fresh)
                        Outcome.Ok(fresh)
                    } else {
                        val saved = old.copy(name = trimmed, color = color, updatedAt = now)
                        repository.update(saved)
                        Outcome.Ok(saved)
                    }
                }
            }
        }
    }
