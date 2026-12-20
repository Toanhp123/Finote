package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

class ObserveTagsUseCase
    @Inject
    constructor(
        private val repository: TagRepository,
    ) {
        // SQLite NOCASE folds ASCII only, so "Đà Lạt" would sort after "Zebra" there.
        operator fun invoke(): Flow<List<Tag>> {
            val collator = Collator.getInstance(Locale.forLanguageTag("vi")).apply { strength = Collator.PRIMARY }
            return repository.observeTags().map { tags -> tags.sortedWith { a, b -> collator.compare(a.name, b.name) } }
        }
    }
