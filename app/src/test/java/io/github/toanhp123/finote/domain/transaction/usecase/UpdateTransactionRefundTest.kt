package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Edits that link, convert or follow refunds, and the edits the refund rules refuse. */
class UpdateTransactionRefundTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-11-15T07:00:00Z"), zone)
    private val repo =
        FakeTransactionRepository(
            activeAccounts = setOf(A, B),
            categories =
                mapOf(
                    "food" to CategoryType.EXPENSE,
                    "fun" to CategoryType.EXPENSE,
                    "pay" to CategoryType.INCOME,
                ),
        )
    private val update = UpdateTransactionUseCase(repo, FakeTagRepository(), FakeTransactionRunner(), clock)

    // 23:30 local on 14/11.
    private val at = Instant.parse("2026-11-14T16:30:00Z").toEpochMilli()
    private val date = LocalDate.of(2026, 11, 14)

    private val spend =
        row("spend", TransactionType.EXPENSE, 150_000).copy(categoryId = "food", isExcludedFromAnalytics = true)
    private val refund =
        row("ref", TransactionType.REFUND, 40_000).copy(
            categoryId = "food",
            isExcludedFromAnalytics = true,
            refundForTransactionId = "spend",
        )
    private val income =
        row("inc", TransactionType.INCOME, 40_000).copy(
            postBalance = 5_000_000L,
            notificationLogId = "log1",
            source = TransactionSource.NOTIFICATION_PARSER,
        )

    private fun row(
        id: String,
        type: TransactionType,
        amount: Long,
    ) = tx(type, amount, at = at).copy(id = id, createdAt = 1L, updatedAt = 1L)

    private fun put(vararg rows: Transaction) = rows.forEach { repo.stored[it.id] = it }

    private fun editOf(
        amount: Long,
        type: TransactionType,
        link: String? = null,
        category: String? = null,
        note: String = "",
        excluded: Boolean = false,
    ) = TransactionEdit(
        TransactionFields(amount, 0, type, A, null, category, link),
        date,
        note,
        excluded,
        ReimbursementStatus.NONE,
    )

    private fun saved(id: String) = repo.stored.getValue(id)

    @Test
    fun `income turned into a linked refund takes the original category and flag`() =
        runTest {
            put(spend, income)
            val edit = editOf(40_000, TransactionType.REFUND, link = "spend", category = "fun", excluded = false)
            assertEquals(Outcome.Ok(Unit), update("inc", edit))
            with(saved("inc")) {
                assertEquals(TransactionType.REFUND, type)
                assertEquals("spend", refundForTransactionId)
                assertEquals("food", categoryId)
                assertTrue(isExcludedFromAnalytics)
            }
        }

    @Test
    fun `income turned into a refund keeps id, postBalance and notificationLogId`() =
        runTest {
            put(spend, income)
            assertEquals(Outcome.Ok(Unit), update("inc", editOf(40_000, TransactionType.REFUND, link = "spend")))
            with(saved("inc")) {
                assertEquals(5_000_000L, postBalance)
                assertEquals("log1", notificationLogId)
                assertEquals(TransactionSource.NOTIFICATION_PARSER, source)
            }
        }

    @Test
    fun `income turned into an unlinked refund keeps the chosen expense category`() =
        runTest {
            put(income)
            val edit = editOf(40_000, TransactionType.REFUND, category = "fun", excluded = true)
            assertEquals(Outcome.Ok(Unit), update("inc", edit))
            with(saved("inc")) {
                assertNull(refundForTransactionId)
                assertEquals("fun", categoryId)
                assertFalse(isExcludedFromAnalytics)
            }
        }

    @Test
    fun `refund back to income clears link and category`() =
        runTest {
            put(spend, refund)
            assertEquals(Outcome.Ok(Unit), update("ref", editOf(40_000, TransactionType.INCOME, category = "food")))
            with(saved("ref")) {
                assertEquals(TransactionType.INCOME, type)
                assertNull(refundForTransactionId)
                assertNull(categoryId)
                assertFalse(isExcludedFromAnalytics)
            }
        }

    @Test
    fun `note edit on a linked refund keeps the original flag`() =
        runTest {
            put(spend, refund.copy(isExcludedFromAnalytics = false, categoryId = null))
            val edit = editOf(40_000, TransactionType.REFUND, link = "spend", category = "fun", note = "x")
            assertEquals(Outcome.Ok(Unit), update("ref", edit))
            assertEquals("x", saved("ref").note)
            assertTrue(saved("ref").isExcludedFromAnalytics)
            assertEquals("food", saved("ref").categoryId)
        }

    @Test
    fun `note edit on a refund whose original is deleted saves and keeps the id and the flag`() =
        runTest {
            put(spend.copy(deletedAt = 5L), refund)
            val edit = editOf(900_000, TransactionType.REFUND, link = "spend", category = "fun", note = "x")
            assertEquals(Outcome.Ok(Unit), update("ref", edit))
            with(saved("ref")) {
                assertEquals("spend", refundForTransactionId)
                assertEquals("fun", categoryId)
                assertTrue(isExcludedFromAnalytics)
                assertEquals(900_000L, amount)
            }
        }

    @Test
    fun `note edit on a refund whose original is missing saves and keeps the id`() =
        runTest {
            put(refund)
            val edit = editOf(40_000, TransactionType.REFUND, link = "spend", category = "food", note = "x")
            assertEquals(Outcome.Ok(Unit), update("ref", edit))
            assertEquals("spend", saved("ref").refundForTransactionId)
            assertTrue(saved("ref").isExcludedFromAnalytics)
        }

    @Test
    fun `raising a linked refund within the room saves`() =
        runTest {
            put(spend, refund, row("other", TransactionType.REFUND, 50_000).copy(refundForTransactionId = "spend"))
            assertEquals(
                Outcome.Ok(Unit),
                update("ref", editOf(100_000, TransactionType.REFUND, link = "spend")),
            )
            assertEquals(100_000L, saved("ref").amount)
        }

    @Test
    fun `raising a linked refund past the room is RefundExceedsOriginal`() =
        runTest {
            put(spend, refund, row("other", TransactionType.REFUND, 50_000).copy(refundForTransactionId = "spend"))
            val result = update("ref", editOf(100_001, TransactionType.REFUND, link = "spend"))
            assertEquals(Outcome.Err(TransactionError.RefundExceedsOriginal(100_000)), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `relink to another spend checks that spend's room`() =
        runTest {
            val other = row("spend2", TransactionType.EXPENSE, 60_000).copy(categoryId = "fun")
            put(spend, other, refund)
            val tooBig = update("ref", editOf(60_001, TransactionType.REFUND, link = "spend2"))
            assertEquals(Outcome.Err(TransactionError.RefundExceedsOriginal(60_000)), tooBig)
            assertEquals(0, repo.writes)
            assertEquals(Outcome.Ok(Unit), update("ref", editOf(60_000, TransactionType.REFUND, link = "spend2")))
            assertEquals("spend2", saved("ref").refundForTransactionId)
            assertEquals("fun", saved("ref").categoryId)
            assertFalse(saved("ref").isExcludedFromAnalytics)
        }

    @Test
    fun `edit of a linked refund to EXPENSE is refused`() =
        runTest {
            put(spend, refund)
            val result = update("ref", editOf(40_000, TransactionType.EXPENSE, link = "spend"))
            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `refund to expense or transfer without a link is UnsupportedType`() =
        runTest {
            put(spend, refund)
            val toExpense = update("ref", editOf(40_000, TransactionType.EXPENSE))
            assertEquals(Outcome.Err(TransactionError.UnsupportedType), toExpense)
            val transfer = TransactionFields(40_000, 0, TransactionType.TRANSFER, A, B, null)
            val toTransfer = update("ref", TransactionEdit(transfer, date, "", false, ReimbursementStatus.NONE))
            assertEquals(Outcome.Err(TransactionError.UnsupportedType), toTransfer)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `expense to refund is UnsupportedType`() =
        runTest {
            put(spend, row("other", TransactionType.EXPENSE, 10_000))
            val result = update("other", editOf(10_000, TransactionType.REFUND, link = "spend"))
            assertEquals(Outcome.Err(TransactionError.UnsupportedType), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `lowering a spend below its refunds is RefundsExceedAmount`() =
        runTest {
            put(spend, refund)
            val result = update("spend", editOf(39_999, TransactionType.EXPENSE, category = "food"))
            assertEquals(Outcome.Err(TransactionError.RefundsExceedAmount), result)
            assertEquals(0, repo.writes)
            assertEquals(Outcome.Ok(Unit), update("spend", editOf(40_000, TransactionType.EXPENSE, category = "food")))
        }

    @Test
    fun `changing a spend with refunds to income is SpendHasRefunds`() =
        runTest {
            put(spend, refund)
            val result = update("spend", editOf(150_000, TransactionType.INCOME))
            assertEquals(Outcome.Err(TransactionError.SpendHasRefunds), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `changing a spend category rewrites its linked refunds`() =
        runTest {
            val gone = refund.copy(id = "gone", deletedAt = 3L)
            put(spend, refund, gone)
            val edit = editOf(150_000, TransactionType.EXPENSE, category = "fun", excluded = false)
            assertEquals(Outcome.Ok(Unit), update("spend", edit))
            assertEquals("fun", saved("ref").categoryId)
            assertFalse(saved("ref").isExcludedFromAnalytics)
            assertEquals(clock.millis(), saved("ref").updatedAt)
            assertEquals(gone, saved("gone"))
        }

    @Test
    fun `changing only the flag of a spend rewrites its linked refunds`() =
        runTest {
            put(spend.copy(isExcludedFromAnalytics = false), refund.copy(isExcludedFromAnalytics = false))
            val edit = editOf(150_000, TransactionType.EXPENSE, category = "food", excluded = true)
            assertEquals(Outcome.Ok(Unit), update("spend", edit))
            assertTrue(saved("ref").isExcludedFromAnalytics)
        }

    @Test
    fun `a spend edit that changes neither category nor flag does not touch its refunds`() =
        runTest {
            put(spend, refund)
            val edit = editOf(150_000, TransactionType.EXPENSE, category = "food", excluded = true, note = "x")
            assertEquals(Outcome.Ok(Unit), update("spend", edit))
            assertEquals(1, repo.writes)
            assertEquals(refund, saved("ref"))
        }

    @Test
    fun `an unlinked refund out of reports stays out when its category changes`() =
        runTest {
            put(refund.copy(refundForTransactionId = null))
            assertEquals(Outcome.Ok(Unit), update("ref", editOf(40_000, TransactionType.REFUND, category = "fun")))
            assertEquals("fun", saved("ref").categoryId)
            assertTrue(saved("ref").isExcludedFromAnalytics)
        }

    @Test
    fun `unlink keeps the category and clears the flag`() =
        runTest {
            put(spend, refund)
            assertEquals(Outcome.Ok(Unit), update("ref", editOf(40_000, TransactionType.REFUND, category = "food")))
            with(saved("ref")) {
                assertNull(refundForTransactionId)
                assertEquals("food", categoryId)
                assertFalse(isExcludedFromAnalytics)
            }
        }

    @Test
    fun `link to a deleted spend is InvalidRefundLink`() =
        runTest {
            put(spend.copy(deletedAt = 5L), income)
            val result = update("inc", editOf(40_000, TransactionType.REFUND, link = "spend"))
            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `link to a missing or non-expense row is InvalidRefundLink`() =
        runTest {
            put(income)
            val missing = update("inc", editOf(40_000, TransactionType.REFUND, link = "nope"))
            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), missing)
            put(row("other", TransactionType.INCOME, 90_000))
            val notSpend = update("inc", editOf(40_000, TransactionType.REFUND, link = "other"))
            assertEquals(Outcome.Err(TransactionError.InvalidRefundLink), notSpend)
        }

    @Test
    fun `refund sums that overflow are AmountOverflow`() =
        runTest {
            val big = row("spend", TransactionType.EXPENSE, Long.MAX_VALUE)
            val half = Long.MAX_VALUE / 2 + 1
            put(
                big,
                row("r1", TransactionType.REFUND, half).copy(refundForTransactionId = "spend"),
                row("r2", TransactionType.REFUND, half).copy(refundForTransactionId = "spend"),
                income,
            )
            val result = update("inc", editOf(40_000, TransactionType.REFUND, link = "spend"))
            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(0, repo.writes)
        }

    @Test
    fun `editing a spend whose refund sum overflows is AmountOverflow`() =
        runTest {
            val half = Long.MAX_VALUE / 2 + 1
            put(
                row("spend", TransactionType.EXPENSE, Long.MAX_VALUE),
                row("r1", TransactionType.REFUND, half).copy(refundForTransactionId = "spend"),
                row("r2", TransactionType.REFUND, half).copy(refundForTransactionId = "spend"),
            )
            val result = update("spend", editOf(Long.MAX_VALUE, TransactionType.EXPENSE))
            assertEquals(Outcome.Err(TransactionError.AmountOverflow), result)
            assertEquals(0, repo.writes)
        }
}
