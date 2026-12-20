package io.github.toanhp123.finote.data.tag.repository

import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.mapStorageErrors
import io.github.toanhp123.finote.data.database.storage
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.tag.local.entity.TransactionTagCrossRef
import io.github.toanhp123.finote.data.tag.mapper.toDomain
import io.github.toanhp123.finote.data.tag.mapper.toEntity
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TagRepositoryImpl
    @Inject
    constructor(
        private val db: FinoteDatabase,
    ) : TagRepository {
        private val tags = db.tagDao()

        override fun observeTags(): Flow<List<Tag>> =
            tags.observeLive().map { list -> list.map { it.toDomain() } }.mapStorageErrors()

        override suspend fun getTag(id: String): Tag? = storage { tags.getById(id)?.toDomain() }

        override suspend fun getLiveTags(): List<Tag> = storage { tags.getLive().map { it.toDomain() } }

        override suspend fun insert(tag: Tag) {
            db.storageWrite { tags.insert(tag.toEntity()) }
        }

        override suspend fun update(tag: Tag) {
            db.storageWrite { tags.update(tag.toEntity()) }
        }

        override suspend fun getTransactionTagIds(transactionId: String): Set<String> =
            storage { tags.getLiveTagIds(transactionId).toSet() }

        override suspend fun replaceTransactionTags(
            transactionId: String,
            tagIds: Set<String>,
        ) {
            db.storageWrite {
                // The set math is here, not in SQL: `NOT IN ()` on an empty set would delete nothing.
                val current = tags.getLiveTagIds(transactionId).toSet()
                val target = tagIds intersect tags.getLive().mapTo(mutableSetOf()) { it.id }
                (current - target).takeIf { it.isNotEmpty() }?.let { tags.deleteTagRefs(transactionId, it.toList()) }
                tags.insertTagRefs((target - current).map { TransactionTagCrossRef(transactionId, it) })
            }
        }
    }
