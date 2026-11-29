package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.error.TagError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class SaveTagUseCaseTest {
    private val now = Instant.parse("2026-11-29T00:00:00Z")
    private val repo = FakeTagRepository()
    private val runner = FakeTransactionRunner()
    private val save = SaveTagUseCase(repo, runner, Clock.fixed(now, ZoneOffset.UTC))

    @Test
    fun `create stores trimmed name and new id`() =
        runTest {
            val result = save(null, "  Du lịch ", 7)

            val tag = (result as Outcome.Ok).value
            assertEquals("Du lịch", tag.name)
            assertEquals(7, tag.color)
            assertTrue(tag.id.isNotBlank())
            assertEquals(now.toEpochMilli(), tag.createdAt)
            assertEquals(now.toEpochMilli(), tag.updatedAt)
            assertEquals(mapOf(tag.id to tag), repo.stored)
            assertEquals(1, runner.writes)
        }

    @Test
    fun `rename to own name with other case passes`() =
        runTest {
            repo.insert(testTag(id = "t1", name = "tet"))

            val result = save("t1", "Tet", 9)

            val tag = (result as Outcome.Ok).value
            assertEquals("Tet", repo.stored.getValue("t1").name)
            assertEquals(9, tag.color)
            assertEquals(now.toEpochMilli(), tag.updatedAt)
            assertEquals(1L, tag.createdAt)
        }

    @Test
    fun `rename onto another live tag is NameTaken`() =
        runTest {
            repo.insert(testTag(id = "t1", name = "Tết"))
            repo.insert(testTag(id = "t2", name = "Du lịch"))
            val writes = repo.writes

            assertEquals(Outcome.Err(TagError.NameTaken), save("t2", "tết", 1))
            assertEquals(writes, repo.writes)
        }

    @Test
    fun `name of a deleted tag is free again`() =
        runTest {
            repo.insert(testTag(id = "t1", name = "Tết", deletedAt = 5L))

            val result = save(null, "Tết", 1)

            assertNotEquals("t1", (result as Outcome.Ok).value.id)
        }

    @Test
    fun `update of a deleted tag is NotFound`() =
        runTest {
            repo.insert(testTag(id = "t1", deletedAt = 5L))
            val writes = repo.writes

            assertEquals(Outcome.Err(TagError.NotFound), save("t1", "Other", 1))
            assertEquals(Outcome.Err(TagError.NotFound), save("ghost", "Other", 1))
            assertEquals(writes, repo.writes)
        }

    @Test
    fun `blank name is refused before any write`() =
        runTest {
            assertEquals(Outcome.Err(TagError.NameBlank), save(null, "  ", 1))
            assertEquals(0, repo.writes)
        }

    @Test
    fun `a decomposed name is stored precomposed`() =
        runTest {
            val result = save(null, "\u0110a\u0300 La\u0323t", 1)

            assertEquals("\u0110\u00e0 L\u1ea1t", (result as Outcome.Ok).value.name)
        }
}
