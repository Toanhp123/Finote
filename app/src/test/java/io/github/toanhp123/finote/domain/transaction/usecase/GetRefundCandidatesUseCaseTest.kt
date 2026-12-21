package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class GetRefundCandidatesUseCaseTest {
    private val repo = FakeTransactionRepository()
    private val useCase = GetRefundCandidatesUseCase(repo)
    private val day = Duration.ofDays(1).toMillis()
    private val now = 1_000 * day

    private fun spend(
        id: String,
        daysAgo: Long,
        merchant: String? = null,
    ) = tx(TransactionType.EXPENSE, 100_000L, at = now - daysAgo * day)
        .copy(id = id, merchantName = merchant)
        .also { repo.stored[id] = it }

    @Test
    fun `candidates put the same merchant first`() =
        runTest {
            // The fake lists newest first: other, shopee-new, shopee-old. The use case moves Shopee rows up.
            spend("other", 1, "Grab")
            spend("shopee-new", 2, " shopee ")
            spend("shopee-old", 3, "Shopee")

            val ids = useCase("refund", 50_000L, now, "SHOPEE").map { it.id }

            assertEquals(listOf("shopee-new", "shopee-old", "other"), ids)
        }

    @Test
    fun `candidates keep the newest-first order without a merchant`() =
        runTest {
            spend("a", 1)
            spend("b", 2)

            assertEquals(listOf("a", "b"), useCase("refund", 50_000L, now, null).map { it.id })
        }

    @Test
    fun `candidates reach back 180 days and not further`() =
        runTest {
            spend("edge", 180)
            spend("old", 181)

            assertEquals(listOf("edge"), useCase("refund", 50_000L, now, null).map { it.id })
        }

    @Test
    fun `candidates skip a spend without enough room`() =
        runTest {
            spend("full", 1)

            assertEquals(emptyList<String>(), useCase("refund", 100_001L, now, null).map { it.id })
        }
}
