package io.github.toanhp123.finote.data.tag.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.domain.tag.model.Tag
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagRepositoryImplTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val repository by lazy { TagRepositoryImpl(dbRule.db) }

    private fun tag(
        id: String,
        name: String,
        isArchived: Boolean = false,
        deletedAt: Long? = null,
    ) = Tag(id, name, color = 0xFF1565C0.toInt(), isArchived, createdAt = 5L, updatedAt = 6L, deletedAt = deletedAt)

    @Test
    fun `insert get and update round trip`() =
        runTest {
            val original = tag("t1", "Du lịch")
            repository.insert(original)
            assertEquals(original, repository.getTag("t1"))
            assertNull(repository.getTag("ghost"))

            val changed = original.copy(name = "Công tác", isArchived = true, updatedAt = 7L)
            repository.update(changed)
            assertEquals(changed, repository.getTag("t1"))
        }

    @Test
    fun `observeTags hides deleted and keeps archived, ordered ignoring case`() =
        runTest {
            repository.insert(tag("t-b", "beta"))
            repository.insert(tag("t-a", "Alpha", isArchived = true))
            repository.insert(tag("t-gone", "Aardvark", deletedAt = 9L))

            repository.observeTags().test {
                assertEquals(listOf("t-a", "t-b"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf("t-a", "t-b"), repository.getLiveTags().map { it.id })
            assertEquals(9L, repository.getTag("t-gone")?.deletedAt)
        }

    private suspend fun seedRow(vararg tags: Tag) {
        dbRule.db.accountDao().insert(account())
        dbRule.db.transactionDao().insert(transaction(id = "tx-1"))
        tags.forEach { repository.insert(it) }
    }

    private suspend fun refs() =
        dbRule.db
            .tagDao()
            .getTagRefs("tx-1")
            .map { it.tagId }
            .toSet()

    @Test
    fun `replace keeps the cross-ref of a deleted tag`() =
        runTest {
            seedRow(tag("a", "A"), tag("b", "B"))
            repository.replaceTransactionTags("tx-1", setOf("a", "b"))
            repository.update(tag("b", "B", deletedAt = 9L))

            repository.replaceTransactionTags("tx-1", emptySet())

            assertEquals(setOf("b"), refs())
        }

    @Test
    fun `replace with an empty set removes every live tag`() =
        runTest {
            seedRow(tag("a", "A"), tag("c", "C"))
            repository.replaceTransactionTags("tx-1", setOf("a", "c"))

            repository.replaceTransactionTags("tx-1", emptySet())

            assertEquals(emptySet<String>(), refs())
        }

    @Test
    fun `replace skips ids of deleted or missing tags`() =
        runTest {
            seedRow(tag("a", "A"), tag("gone", "Gone", deletedAt = 9L))

            repository.replaceTransactionTags("tx-1", setOf("a", "gone", "ghost"))

            assertEquals(setOf("a"), refs())
        }

    @Test
    fun `replace with the same set changes nothing`() =
        runTest {
            seedRow(tag("a", "A"), tag("c", "C"))
            repository.replaceTransactionTags("tx-1", setOf("a", "c"))

            repository.replaceTransactionTags("tx-1", setOf("a", "c"))

            assertEquals(setOf("a", "c"), refs())
        }

    @Test
    fun `replace swaps only the difference and getTransactionTagIds hides deleted tags`() =
        runTest {
            seedRow(tag("a", "A"), tag("c", "C"), tag("d", "D", isArchived = true), tag("b", "B"))
            repository.replaceTransactionTags("tx-1", setOf("a", "c", "b"))
            repository.update(tag("b", "B", deletedAt = 9L))

            repository.replaceTransactionTags("tx-1", setOf("c", "d"))

            assertEquals(setOf("c", "d"), repository.getTransactionTagIds("tx-1"))
            assertEquals(setOf("b", "c", "d"), refs())
        }
}
