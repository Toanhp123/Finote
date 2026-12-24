package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GetOpenedTransactionUseCaseTest {
    private val repo = FakeTransactionRepository(activeAccounts = setOf(A))
    private val useCase = GetOpenedTransactionUseCase(repo, FakeTransferPairRepository(repo))
    private val spend = put(tx(TransactionType.EXPENSE, 100_000).copy(id = "spend"))

    private fun put(row: Transaction) = row.also { repo.stored[it.id] = it }

    private fun refund(
        id: String,
        amount: Long,
    ) = put(tx(TransactionType.REFUND, amount).copy(id = id, refundForTransactionId = "spend"))

    @Test
    fun `a deleted row reads as null`() =
        runTest {
            put(spend.copy(deletedAt = 1))

            assertNull(useCase("spend"))
            assertNull(useCase("missing"))
        }

    @Test
    fun `a spend sums its live refunds`() =
        runTest {
            refund("r1", 40_000)
            refund("r2", 10_000)
            put(refund("r3", 5_000).copy(deletedAt = 1))

            assertEquals(50_000L, useCase("spend")?.refundedTotal)
        }

    @Test
    fun `a refund names its live original`() =
        runTest {
            refund("r1", 40_000)

            val opened = useCase("r1")

            assertEquals(spend, opened?.original)
            assertEquals(listOf(TransactionAction.EDIT, TransactionAction.DELETE), opened?.actions)
        }

    @Test
    fun `a refund whose original is deleted has no original`() =
        runTest {
            refund("r1", 40_000)
            put(spend.copy(deletedAt = 1))

            val opened = useCase("r1")

            assertNull(opened?.original)
            assertEquals(true, opened?.actions?.contains(TransactionAction.CHANGE_CATEGORY))
        }

    @Test
    fun `a paired row offers to split`() =
        runTest {
            put(spend.copy(id = "original", deletedAt = 1, pairedIntoId = "spend"))

            val opened = useCase("spend")

            assertEquals(true, opened?.actions?.contains(TransactionAction.UNPAIR))
            assertEquals(true, opened?.isPaired)
        }

    @Test
    fun `a row on an archived account has no action`() =
        runTest {
            put(spend.copy(id = "archived", accountId = B))

            assertEquals(emptyList<TransactionAction>(), useCase("archived")?.actions)
        }
}
