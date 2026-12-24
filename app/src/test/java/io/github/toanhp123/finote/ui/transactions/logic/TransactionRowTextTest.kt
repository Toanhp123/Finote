package io.github.toanhp123.finote.ui.transactions.logic

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.adjustment
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class TransactionRowTextTest {
    private val names = mapOf(A to "Vietcombank", B to "MoMo", "cash" to "Tiền mặt")

    @Test
    fun `money kind follows the transaction type`() {
        assertEquals(MoneyKind.Income, moneyKindOf(tx(TransactionType.INCOME, 1)))
        assertEquals(MoneyKind.Income, moneyKindOf(tx(TransactionType.REFUND, 1)))
        assertEquals(MoneyKind.Expense, moneyKindOf(tx(TransactionType.EXPENSE, 1)))
        assertEquals(MoneyKind.Transfer, moneyKindOf(tx(TransactionType.TRANSFER, 1, to = B)))
        assertEquals(MoneyKind.Income, moneyKindOf(adjustment(AdjustmentDirection.IN, 1)))
        assertEquals(MoneyKind.Expense, moneyKindOf(adjustment(AdjustmentDirection.OUT, 1)))
    }

    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val food = testCategory("food")
    private val spend = tx(TransactionType.EXPENSE, 1, account = "cash")

    private fun title(
        row: Transaction,
        category: Category? = null,
    ) = resources.transactionTitle(row, category)

    private fun subtitle(
        row: Transaction,
        category: Category? = null,
    ) = resources.transactionSubtitle(row, category, names::get)

    private fun text(id: Int) = resources.getString(id)

    @Test
    fun `a spend, an income and a refund go by merchant, then note, then category`() {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND).forEach { type ->
            val row = spend.copy(type = type)

            assertEquals("Grab", title(row.copy(merchantName = " Grab ", note = "Bún bò"), food))
            assertEquals("Bún bò", title(row.copy(merchantName = "  ", note = "Bún bò"), food))
            assertEquals(food.name, title(row.copy(note = "  "), food))
            assertEquals(text(R.string.transactions_uncategorized), title(row))
        }
    }

    @Test
    fun `a row with its own name shows its category, any other its account`() {
        assertEquals(food.name, subtitle(spend.copy(note = "Bún bò"), food))
        assertEquals(text(R.string.transactions_uncategorized), subtitle(spend.copy(note = "Bún bò")))
        assertEquals("Tiền mặt", subtitle(spend, food))
        assertEquals("Tiền mặt", subtitle(spend))
    }

    @Test
    fun `a transfer goes by its type and its accounts, whatever else it holds`() {
        // TransferPairing copies the merchant and the category onto the transfer.
        val transfer =
            tx(TransactionType.TRANSFER, 1, account = A, to = B).copy(merchantName = "Grab", note = "note")

        assertEquals(text(R.string.transactions_transfer), title(transfer, food))
        assertEquals("Vietcombank → MoMo", subtitle(transfer, food))
    }

    @Test
    fun `an adjustment goes by its type and its account`() {
        val row = adjustment(AdjustmentDirection.IN, 1).copy(note = "note")

        assertEquals(text(R.string.transactions_adjustment), title(row))
        assertEquals("Vietcombank", subtitle(row))
    }

    @Test
    fun `a missing account reads as deleted`() {
        val deleted = text(R.string.transactions_deleted_account)

        assertEquals(deleted, subtitle(spend.copy(accountId = "gone")))
        assertEquals(
            "Vietcombank → $deleted",
            subtitle(tx(TransactionType.TRANSFER, 1, account = A, to = "gone")),
        )
    }

    @Test
    fun `the note says pending or refund and nothing else`() {
        val excluded = spend.copy(isExcludedFromAnalytics = true)

        assertNull(resources.transactionNote(spend))
        assertNull(resources.transactionNote(excluded))
        assertNull(resources.transactionNote(excluded.copy(reimbursementStatus = ReimbursementStatus.SETTLED)))
        assertEquals(
            text(R.string.reimbursement_pending),
            resources.transactionNote(excluded.copy(reimbursementStatus = ReimbursementStatus.PENDING)),
        )
        assertEquals(
            text(R.string.refund_label),
            resources.transactionNote(excluded.copy(type = TransactionType.REFUND)),
        )
    }

    @Test
    fun `the destination account sees no transfer fee`() {
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = B).copy(feeAmount = 1_000)

        assertEquals(1_000, transfer.feeSeenFrom(null))
        assertEquals(1_000, transfer.feeSeenFrom(A))
        assertEquals(0, transfer.feeSeenFrom(B))
    }

    @Test
    fun `the note marks an auto-paired transfer`() {
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = B)

        assertNull(resources.transactionNote(transfer))
        assertEquals(
            text(R.string.transactions_auto_paired),
            resources.transactionNote(transfer, isAutoPaired = true),
        )
    }

    @Test
    fun `the state says why a row is muted unless its note does`() {
        val excluded = spend.copy(isExcludedFromAnalytics = true)

        assertNull(resources.transactionState(spend))
        assertEquals(text(R.string.transactions_not_in_reports), resources.transactionState(excluded))
        assertNull(resources.transactionState(excluded.copy(reimbursementStatus = ReimbursementStatus.PENDING)))
        assertEquals(
            text(R.string.reimbursement_settled),
            resources.transactionState(excluded.copy(reimbursementStatus = ReimbursementStatus.SETTLED)),
        )
    }
}
