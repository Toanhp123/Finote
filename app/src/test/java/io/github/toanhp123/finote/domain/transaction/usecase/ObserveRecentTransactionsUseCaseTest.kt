package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

class ObserveRecentTransactionsUseCaseTest {
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-11-15T05:00:00Z"), vn)
    private val transactions = FakeTransactionRepository()
    private val useCase = ObserveRecentTransactionsUseCase(transactions, clock)

    @Test
    fun `end is the start of tomorrow in the clock zone`() =
        runTest {
            val end = OffsetDateTime.parse("2026-11-16T00:00+07:00").toInstant().toEpochMilli()
            transactions.transactionsFlow.value =
                listOf(
                    tx(TransactionType.EXPENSE, 1, at = end - 1).copy(id = "today"),
                    tx(TransactionType.EXPENSE, 1, at = end).copy(id = "tomorrow"),
                )
            assertEquals(listOf("today"), useCase(10, LocalDate.of(2026, 11, 15)).first().map { it.id })
        }
}
