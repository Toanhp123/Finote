package io.github.toanhp123.finote.domain.transaction.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.category
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.domainTx
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.report.model.ReportInput
import io.github.toanhp123.finote.domain.report.service.ReportCalculator
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** Way A on the real Room runner: the refund, its balance and the report agree. */
@RunWith(AndroidJUnit4::class)
class RecordRefundUseCaseTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-03T05:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 3)
    private val accounts get() = dbRule.db.accountDao()
    private val repo by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    private val runner by lazy { RoomTransactionRunner(dbRule.db) }
    private val add by lazy { AddTransactionUseCase(repo, TagRepositoryImpl(dbRule.db), runner, clock) }
    private val record by lazy { RecordRefundUseCase(runner, repo, add, clock) }

    @Before
    fun setUp() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            accounts.insert(account(id = "acc-2"))
            accounts.insert(account(id = "gone").copy(isArchived = true))
            dbRule.db.categoryDao().insert(category(id = "food"))
            val spend =
                domainTx(id = "spend", amount = 100_000L, at = "2026-11-02T00:00:00Z")
                    .copy(categoryId = "food")
            assertEquals(Outcome.Ok(Unit), add(spend))
            assertEquals(Outcome.Ok(Unit), add(spend.copy(id = "hidden", isExcludedFromAnalytics = true)))
        }

    private suspend fun refund(
        amount: Long = 30_000L,
        original: String = "spend",
        account: String = "acc-1",
        note: String = "",
    ) = record(original, amount, account, today, note, emptySet())

    private suspend fun newId() = (refund() as Outcome.Ok).value

    @Test
    fun `records a refund linked to the spend`() =
        runTest {
            val id = newId()

            val saved = checkNotNull(repo.getTransaction(id))
            assertEquals(TransactionType.REFUND, saved.type)
            assertEquals("spend", saved.refundForTransactionId)
            assertEquals(30_000L, saved.amount)
            assertEquals("acc-1", saved.accountId)
            assertEquals("food", saved.categoryId)
            assertFalse(saved.isExcludedFromAnalytics)
            assertEquals(TransactionSource.MANUAL, saved.source)
            assertEquals(clock.millis(), saved.timestamp)
            assertEquals(clock.millis(), saved.createdAt)
            assertEquals(listOf(id), repo.getLinkedRefunds("spend").map { it.id })
        }

    @Test
    fun `note is trimmed and another day is local noon`() =
        runTest {
            val day = LocalDate.of(2026, 11, 2)

            val id = (record("spend", 1_000L, "acc-1", day, "  back ", emptySet()) as Outcome.Ok).value

            val saved = checkNotNull(repo.getTransaction(id))
            assertEquals("back", saved.note)
            assertEquals(Instant.parse("2026-11-02T12:00:00Z").toEpochMilli(), saved.timestamp)
        }

    @Test
    fun `refund of a hidden spend is hidden too`() =
        runTest {
            val id = (refund(original = "hidden") as Outcome.Ok).value

            assertTrue(checkNotNull(repo.getTransaction(id)).isExcludedFromAnalytics)
        }

    @Test
    fun `refund lowers the spend of its own month`() =
        runTest {
            val id = newId()

            val rows = listOf("spend", id).map { checkNotNull(repo.getTransaction(it)) }
            val report =
                ReportCalculator.monthReport(
                    ReportInput(rows, emptySet(), emptyList(), ZoneOffset.UTC),
                    YearMonth.of(2026, 11),
                    today,
                )

            assertEquals(70_000L, report.expense)
            assertEquals(0L, report.income)
        }

    @Test
    fun `amount over the room is RefundExceedsOriginal`() =
        runTest {
            assertEquals(Outcome.Err(TransactionError.RefundExceedsOriginal(100_000L)), refund(100_001L))
            assertEquals(emptyList<Any>(), repo.getLinkedRefunds("spend"))
            refund(60_000L)

            assertEquals(Outcome.Err(TransactionError.RefundExceedsOriginal(40_000L)), refund(40_001L))
            assertTrue(refund(40_000L) is Outcome.Ok)
        }

    @Test
    fun `deleted or unknown original is InvalidRefundLink`() =
        runTest {
            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), refund(original = "nope"))
            repo.softDelete("spend", 5L)

            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), refund())
            assertEquals(emptyList<Any>(), repo.getLinkedRefunds("spend"))
        }

    @Test
    fun `archived account is AccountUnusable and nothing is stored`() =
        runTest {
            val before = checkNotNull(accounts.getById("gone"))

            assertEquals(Outcome.Err(TransactionError.AccountUnusable), refund(account = "gone"))

            assertEquals(emptyList<Any>(), repo.getLinkedRefunds("spend"))
            assertEquals(before, accounts.getById("gone"))
        }

    @Test
    fun `balance of the receiving account goes up by the amount`() =
        runTest {
            val before = checkNotNull(accounts.getById("acc-2")).currentBalance

            refund(amount = 30_000L, account = "acc-2")

            assertEquals(before + 30_000L, accounts.getById("acc-2")?.currentBalance)
        }
}
