package io.github.toanhp123.finote.domain.tag.usecase

import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.error.TagError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DeleteTagUseCaseTest {
    private val first = Instant.parse("2026-11-29T00:00:00Z")
    private val repo = FakeTagRepository()
    private val runner = FakeTransactionRunner()

    private fun deleteAt(instant: Instant) = DeleteTagUseCase(repo, runner, Clock.fixed(instant, ZoneOffset.UTC))

    @Test
    fun `delete twice is Ok and keeps the first deletedAt`() =
        runTest {
            repo.insert(testTag(id = "t1"))

            assertEquals(Outcome.Ok(Unit), deleteAt(first)("t1"))
            val writes = repo.writes
            assertEquals(Outcome.Ok(Unit), deleteAt(first.plusSeconds(60))("t1"))

            assertEquals(first.toEpochMilli(), repo.stored.getValue("t1").deletedAt)
            assertEquals(first.toEpochMilli(), repo.stored.getValue("t1").updatedAt)
            assertEquals(writes, repo.writes)
        }

    @Test
    fun `delete of a missing tag is NotFound`() =
        runTest {
            assertEquals(Outcome.Err(TagError.NotFound), deleteAt(first)("ghost"))
            assertEquals(0, repo.writes)
        }
}
