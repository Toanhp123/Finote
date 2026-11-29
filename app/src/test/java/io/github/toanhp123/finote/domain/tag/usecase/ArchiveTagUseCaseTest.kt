package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.error.TagError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ArchiveTagUseCaseTest {
    private val now = Instant.parse("2026-11-29T00:00:00Z")
    private val repo = FakeTagRepository()
    private val archive = ArchiveTagUseCase(repo, FakeTransactionRunner(), Clock.fixed(now, ZoneOffset.UTC))

    @Test
    fun `archive then restore flips the flag and stamps updatedAt`() =
        runTest {
            repo.insert(testTag(id = "t1"))

            assertEquals(Outcome.Ok(Unit), archive("t1", true))
            assertTrue(repo.stored.getValue("t1").isArchived)
            assertEquals(now.toEpochMilli(), repo.stored.getValue("t1").updatedAt)

            assertEquals(Outcome.Ok(Unit), archive("t1", false))
            assertFalse(repo.stored.getValue("t1").isArchived)
        }

    @Test
    fun `archive of a deleted tag is NotFound`() =
        runTest {
            repo.insert(testTag(id = "t1", deletedAt = 5L))
            val writes = repo.writes

            assertEquals(Outcome.Err(TagError.NotFound), archive("t1", true))
            assertEquals(Outcome.Err(TagError.NotFound), archive("ghost", true))
            assertEquals(writes, repo.writes)
        }
}
