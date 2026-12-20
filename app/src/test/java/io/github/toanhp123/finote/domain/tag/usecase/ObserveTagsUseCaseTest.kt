package io.github.toanhp123.finote.domain.tag.usecase

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ObserveTagsUseCaseTest {
    @Test
    fun `tags sort by Vietnamese name`() =
        runTest {
            val repo =
                FakeTagRepository(
                    listOf(testTag("1", "Zebra"), testTag("2", "Đà Lạt"), testTag("3", "an uống")),
                )

            ObserveTagsUseCase(repo)().test {
                assertEquals(listOf("an uống", "Đà Lạt", "Zebra"), awaitItem().map { it.name })
                cancelAndIgnoreRemainingEvents()
            }
        }
}
