package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Keeps every row, soft-deleted ones too, like the real repository. [writes] counts insert and update calls.
 * [refsOf] holds the cross-refs of a transaction; [replaceTransactionTags] does the same set math as the real one.
 */
class FakeTagRepository(
    tags: List<Tag> = emptyList(),
) : TagRepository {
    private val state = MutableStateFlow(tags.associateBy { it.id })
    val stored: Map<String, Tag> get() = state.value
    var writes = 0
        private set

    /** When set, every emission of [observeTags] throws it, as a Room error in a running query would. */
    var observeFailure: StorageException? = null

    override fun observeTags(): Flow<List<Tag>> =
        state.map { rows ->
            observeFailure?.let { throw it }
            rows.values.filter { it.deletedAt == null }
        }

    override suspend fun getTag(id: String): Tag? = state.value[id]

    override suspend fun getLiveTags(): List<Tag> = state.value.values.filter { it.deletedAt == null }

    override suspend fun insert(tag: Tag) {
        writes++
        state.value += tag.id to tag
    }

    override suspend fun update(tag: Tag) {
        writes++
        state.value += tag.id to tag
    }

    private val refs = mutableMapOf<String, Set<String>>()

    private fun isLive(id: String) = state.value[id]?.let { it.deletedAt == null } == true

    fun refsOf(transactionId: String): Set<String> = refs[transactionId].orEmpty()

    override suspend fun getTransactionTagIds(transactionId: String): Set<String> =
        refsOf(transactionId).filterTo(mutableSetOf()) { isLive(it) }

    override suspend fun replaceTransactionTags(
        transactionId: String,
        tagIds: Set<String>,
    ) {
        val current = getTransactionTagIds(transactionId)
        val target = tagIds.filterTo(mutableSetOf()) { isLive(it) }
        refs[transactionId] = refsOf(transactionId) - (current - target) + (target - current)
    }
}

fun testTag(
    id: String = "tag-1",
    name: String = "Tết",
    isArchived: Boolean = false,
    deletedAt: Long? = null,
): Tag = Tag(id, name, color = 0xFF1565C0.toInt(), isArchived, createdAt = 1L, updatedAt = 1L, deletedAt = deletedAt)
