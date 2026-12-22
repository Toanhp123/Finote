package io.github.toanhp123.finote.data.account.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.usecase.SaveAccountUseCase
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.service.isPairable
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A limit change and the stored card readings (available limit minus limit). All amounts are made up. */
@RunWith(AndroidJUnit4::class)
class AccountCreditLimitTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-15T00:00:00Z"), ZoneOffset.UTC)
    private val at = Instant.parse("2026-11-10T00:00:00Z").toEpochMilli()
    private lateinit var repo: AccountRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl

    @Before
    fun setUp() {
        repo = AccountRepositoryImpl(dbRule.db, clock)
        transactions = TransactionRepositoryImpl(dbRule.db, clock)
    }

    private suspend fun insertCard(
        limit: Long?,
        start: Long = -1_000_000L,
        isInitialized: Boolean = true,
    ) = dbRule.db.accountDao().insert(
        account(id = CARD, type = AccountType.CREDIT_CARD, currentBalance = start)
            .copy(creditLimit = limit, isInitialized = isInitialized),
    )

    private suspend fun insertBank() = dbRule.db.accountDao().insert(account(id = BANK, currentBalance = 5_000_000L))

    private fun row(
        id: String,
        type: TransactionType,
        amount: Long,
        accountId: String,
        postBalance: Long?,
        toAccountId: String? = null,
    ) = Transaction(
        id = id,
        amount = amount,
        feeAmount = 0L,
        type = type,
        adjustmentDirection = null,
        accountId = accountId,
        toAccountId = toAccountId,
        timestamp = at,
        deletedAt = null,
        createdAt = 1L,
        updatedAt = 1L,
        source = TransactionSource.NOTIFICATION_PARSER,
        postBalance = postBalance,
    )

    /** A 200 000 card spend: with a limit of 10 000 000 its reading is -1 200 000. */
    private fun spend(
        postBalance: Long?,
        id: String = "spend",
    ) = row(id, TransactionType.EXPENSE, 200_000L, CARD, postBalance)

    /** A 500 000 payment from the bank into the card, one hour after the spend. */
    private fun payment(
        toPostBalance: Long,
        id: String = "xfer",
    ) = row(id, TransactionType.TRANSFER, 500_000L, BANK, postBalance = 4_500_000L, toAccountId = CARD)
        .copy(timestamp = at + HOUR, toTimestamp = at + HOUR, toPostBalance = toPostBalance)

    private suspend fun accountRow(id: String = CARD) = checkNotNull(dbRule.db.accountDao().getById(id))

    private suspend fun stored(id: String) = checkNotNull(dbRule.db.transactionDao().getById(id))

    private suspend fun driftKey(id: String = CARD) = transactions.getDriftKey(id)

    @Test
    fun `limit edit shifts own readings and transfers into the card`() =
        runTest {
            insertCard(limit = 10_000_000L)
            insertBank()
            transactions.add(spend(postBalance = -1_200_000L))
            transactions.add(payment(toPostBalance = -700_000L))
            assertNull(driftKey())

            repo.setCreditLimit(CARD, 12_000_000L, now = 50L)

            assertEquals(12_000_000L, accountRow().creditLimit)
            assertEquals(-3_200_000L, stored("spend").postBalance)
            assertEquals(-2_700_000L, stored("xfer").toPostBalance)
            assertEquals(-1_000_000L, accountRow().initialBalance)
            assertEquals(-700_000L, accountRow().currentBalance)
            assertNotNull(driftKey())
        }

    @Test
    fun `limit edit shifts deleted rows too`() =
        runTest {
            insertCard(limit = 10_000_000L)
            insertBank()
            transactions.add(spend(postBalance = -1_200_000L).copy(deletedAt = 5L, updatedAt = 5L))
            transactions.add(payment(toPostBalance = -700_000L).copy(deletedAt = 6L, updatedAt = 6L))

            repo.setCreditLimit(CARD, 8_000_000L, now = 50L)

            assertEquals(800_000L, stored("spend").postBalance)
            assertEquals(5L, stored("spend").deletedAt)
            assertEquals(5L, stored("spend").updatedAt)
            assertEquals(1_300_000L, stored("xfer").toPostBalance)
            assertEquals(6L, stored("xfer").deletedAt)
            assertEquals(6L, stored("xfer").updatedAt)
            assertEquals(-1_000_000L, accountRow().currentBalance)
            assertNull(driftKey())
        }

    @Test
    fun `first limit shifts nothing`() =
        runTest {
            insertCard(limit = null)
            transactions.add(spend(postBalance = -1_200_000L))

            repo.setCreditLimit(CARD, 10_000_000L, now = 50L)

            assertEquals(10_000_000L, accountRow().creditLimit)
            assertEquals(-1_200_000L, stored("spend").postBalance)
            assertEquals(-1_200_000L, accountRow().currentBalance)
            assertNull(driftKey())
        }

    @Test
    fun `limit typo on a provisional card is repaired start included`() =
        runTest {
            // Typed 100 000 000 for 10 000 000: the readings and the start are off by 90 000 000, and chain cleanly.
            insertCard(limit = 100_000_000L, start = -91_000_000L, isInitialized = false)
            transactions.add(spend(postBalance = -91_200_000L))
            assertNull(driftKey())

            repo.setCreditLimit(CARD, 10_000_000L, now = 50L)

            assertEquals(-1_200_000L, stored("spend").postBalance)
            assertEquals(-1_000_000L, accountRow().initialBalance)
            assertEquals(-1_200_000L, accountRow().currentBalance)
            assertEquals(false, accountRow().isInitialized)
            assertNull(driftKey())
        }

    @Test
    fun `limit edit then unpair leaves no drift`() =
        runTest {
            insertCard(limit = 100_000_000L)
            insertBank()
            transactions.add(payment(toPostBalance = -90_500_000L))
            val hidden = { original: Transaction -> original.copy(deletedAt = 5L, pairedIntoId = "xfer") }
            transactions.add(hidden(row("in", TransactionType.INCOME, 500_000L, CARD, -90_500_000L)))
            transactions.add(hidden(row("out", TransactionType.EXPENSE, 500_000L, BANK, 4_500_000L)))
            assertNotNull(driftKey())

            repo.setCreditLimit(CARD, 10_000_000L, now = 50L)
            assertNull(driftKey())
            TransferPairRepositoryImpl(dbRule.db, clock).unpair("xfer", now = 60L)

            assertEquals(-500_000L, stored("in").postBalance)
            assertNull(stored("in").deletedAt)
            assertEquals(4_500_000L, stored("out").postBalance)
            assertEquals(-500_000L, accountRow().currentBalance)
            assertEquals(4_500_000L, accountRow(BANK).currentBalance)
            assertNull(driftKey())
            assertNull(driftKey(BANK))
        }

    @Test
    fun `shifted card income keeps updatedAt and still pairs`() =
        runTest {
            insertCard(limit = 10_000_000L)
            transactions.add(row("in", TransactionType.INCOME, 500_000L, CARD, -500_000L))

            repo.setCreditLimit(CARD, 12_000_000L, now = 50L)

            val income = stored("in")
            assertEquals(-2_500_000L, income.postBalance)
            assertEquals(1L, income.updatedAt)
            assertTrue(isPairable(income.toDomain()))
            assertEquals(-500_000L, accountRow().currentBalance)
            assertNotNull(driftKey())
        }

    @Test
    fun `limit edit leaves the sender balance of a transfer into the card alone`() =
        runTest {
            insertCard(limit = 10_000_000L)
            insertBank()
            transactions.add(payment(toPostBalance = -500_000L))

            repo.setCreditLimit(CARD, 12_000_000L, now = 50L)

            assertEquals(4_500_000L, stored("xfer").postBalance)
            assertEquals(-2_500_000L, stored("xfer").toPostBalance)
            assertEquals(4_500_000L, accountRow(BANK).currentBalance)
            assertNull(driftKey(BANK))
            assertEquals(-500_000L, accountRow().currentBalance)
            assertNotNull(driftKey())
        }

    @Test
    fun `entering a raised limit clears the drift it caused`() =
        runTest {
            insertCard(limit = 10_000_000L)
            // Available 8 800 000, then the bank raises the limit to 12 000 000 and reports 10 500 000 available.
            transactions.add(spend(postBalance = -1_200_000L))
            transactions.add(
                row("next", TransactionType.EXPENSE, 300_000L, CARD, postBalance = 500_000L).copy(timestamp = at + DAY),
            )
            assertNotNull(driftKey())
            val save = SaveAccountUseCase(repo, RoomTransactionRunner(dbRule.db), clock)
            val edited = checkNotNull(repo.getAccount(CARD)).copy(creditLimit = 12_000_000L)

            assertEquals(Outcome.Ok(Unit), save(edited, startBalance = null))

            assertEquals(-3_200_000L, stored("spend").postBalance)
            assertEquals(-1_500_000L, stored("next").postBalance)
            assertEquals(-1_500_000L, accountRow().currentBalance)
            assertNull(driftKey())
        }

    @Test
    fun `limit shift overflow returns AmountOverflow`() =
        runTest {
            insertCard(limit = 10_000_000L)
            transactions.add(spend(postBalance = -1_200_000L))
            transactions.add(spend(postBalance = Long.MIN_VALUE + 1_000_000L, id = "huge"))
            val before = accountRow()
            val keyBefore = driftKey()
            val save = SaveAccountUseCase(repo, RoomTransactionRunner(dbRule.db), clock)
            val edited = checkNotNull(repo.getAccount(CARD)).copy(name = "Renamed", creditLimit = 12_000_000L)

            val outcome = save(edited, startBalance = null)

            assertEquals(Outcome.Err(AccountError.AmountOverflow), outcome)
            assertEquals(before, accountRow())
            assertEquals(-1_200_000L, stored("spend").postBalance)
            assertEquals(Long.MIN_VALUE + 1_000_000L, stored("huge").postBalance)
            assertEquals(keyBefore, driftKey())
        }

    private companion object {
        const val CARD = "card"
        const val BANK = "bank"
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
