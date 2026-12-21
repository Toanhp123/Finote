package io.github.toanhp123.finote.ui.transactions.logic

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.adjustment
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class TransactionRowTextTest {
    private val names = mapOf(A to "Vietcombank", B to "MoMo", "cash" to "Tiền mặt")
    private val deleted = "Tài khoản đã xóa"
    private val pendingLabel = "Chờ trả"
    private val settledLabel = "Đã trả"

    @Test
    fun `money kind follows the transaction type`() {
        assertEquals(MoneyKind.Income, moneyKindOf(tx(TransactionType.INCOME, 1)))
        assertEquals(MoneyKind.Income, moneyKindOf(tx(TransactionType.REFUND, 1)))
        assertEquals(MoneyKind.Expense, moneyKindOf(tx(TransactionType.EXPENSE, 1)))
        assertEquals(MoneyKind.Transfer, moneyKindOf(tx(TransactionType.TRANSFER, 1, to = B)))
        assertEquals(MoneyKind.Income, moneyKindOf(adjustment(AdjustmentDirection.IN, 1)))
        assertEquals(MoneyKind.Expense, moneyKindOf(adjustment(AdjustmentDirection.OUT, 1)))
    }

    @Test
    fun `subtitle is the account name and the note`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "cash")

        assertEquals("Tiền mặt", rowSubtitle(expense, names::get, deleted, pendingLabel, settledLabel))
        assertEquals(
            "Tiền mặt · Bún bò",
            rowSubtitle(expense.copy(note = "Bún bò"), names::get, deleted, pendingLabel, settledLabel),
        )
    }

    @Test
    fun `a blank note adds no separator`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "cash").copy(note = "  ")

        assertEquals("Tiền mặt", rowSubtitle(expense, names::get, deleted, pendingLabel, settledLabel))
    }

    @Test
    fun `transfer subtitle shows source and destination`() {
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = B)

        assertEquals("Vietcombank → MoMo", rowSubtitle(transfer, names::get, deleted, pendingLabel, settledLabel))
    }

    @Test
    fun `a missing account reads as deleted`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "gone")
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = "gone")

        assertEquals(deleted, rowSubtitle(expense, names::get, deleted, pendingLabel, settledLabel))
        assertEquals("Vietcombank → $deleted", rowSubtitle(transfer, names::get, deleted, pendingLabel, settledLabel))
    }

    @Test
    fun `a reimbursement status adds its label after the account and before the note`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "cash")
        val pending = expense.copy(reimbursementStatus = ReimbursementStatus.PENDING)
        val settled = expense.copy(note = "Bún bò", reimbursementStatus = ReimbursementStatus.SETTLED)

        assertEquals("Tiền mặt · Chờ trả", rowSubtitle(pending, names::get, deleted, pendingLabel, settledLabel))
        assertEquals(
            "Tiền mặt · Đã trả · Bún bò",
            rowSubtitle(settled, names::get, deleted, pendingLabel, settledLabel),
        )
    }

    @Test
    fun `the auto-paired label follows the accounts and comes before the note`() {
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = B).copy(note = "note")

        assertEquals(
            "Vietcombank → MoMo · Tự ghép · note",
            rowSubtitle(transfer, names::get, deleted, pendingLabel, settledLabel, autoPairedLabel = "Tự ghép"),
        )
        assertEquals(
            "Vietcombank → MoMo · note",
            rowSubtitle(transfer, names::get, deleted, pendingLabel, settledLabel, autoPairedLabel = null),
        )
    }

    @Test
    fun `refund subtitle reads accounts then Hoàn tiền then merchant`() {
        val refund = tx(TransactionType.REFUND, 1, account = "cash").copy(merchantName = "Grab", note = "Bún bò")

        assertEquals(
            "Tiền mặt · Hoàn tiền · Grab",
            rowSubtitle(refund, names::get, deleted, pendingLabel, settledLabel, refundLabel = "Hoàn tiền"),
        )
    }

    @Test
    fun `subtitle shows merchant instead of note for expense and income`() {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND).forEach { type ->
            val row = tx(type, 1, account = "cash").copy(merchantName = "Grab", note = "Bún bò")

            assertEquals("Tiền mặt · Grab", rowSubtitle(row, names::get, deleted, pendingLabel, settledLabel))
        }
    }

    @Test
    fun `subtitle keeps the note without a merchant`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "cash").copy(note = "Bún bò")

        assertEquals(
            "Tiền mặt · Bún bò",
            rowSubtitle(expense.copy(merchantName = null), names::get, deleted, pendingLabel, settledLabel),
        )
        assertEquals(
            "Tiền mặt · Bún bò",
            rowSubtitle(expense.copy(merchantName = "  "), names::get, deleted, pendingLabel, settledLabel),
        )
    }

    @Test
    fun `an auto-paired transfer keeps its note`() {
        // TransferPairing copies the merchant onto the transfer; the row still shows the note.
        val transfer = tx(TransactionType.TRANSFER, 1, account = A, to = B).copy(merchantName = "Grab", note = "note")

        assertEquals(
            "Vietcombank → MoMo · note",
            rowSubtitle(transfer, names::get, deleted, pendingLabel, settledLabel),
        )
    }

    @Test
    fun `excluded row says not in reports right after the account`() {
        val expense =
            tx(
                TransactionType.EXPENSE,
                1,
                account = "cash",
            ).copy(note = "Bún bò", isExcludedFromAnalytics = true)

        assertEquals(
            "Tiền mặt · Ngoài báo cáo · Bún bò",
            rowSubtitle(expense, names::get, deleted, pendingLabel, settledLabel, excludedLabel = "Ngoài báo cáo"),
        )
    }

    @Test
    fun `normal row has no excluded label`() {
        val expense = tx(TransactionType.EXPENSE, 1, account = "cash").copy(note = "Bún bò")

        assertEquals(
            "Tiền mặt · Bún bò",
            rowSubtitle(expense, names::get, deleted, pendingLabel, settledLabel, excludedLabel = null),
        )
    }

    @Test
    fun `reimbursement row shows its status, not the excluded label`() {
        val pending =
            tx(TransactionType.EXPENSE, 1, account = "cash")
                .copy(isExcludedFromAnalytics = true, reimbursementStatus = ReimbursementStatus.PENDING)

        assertEquals(
            "Tiền mặt · Chờ trả",
            rowSubtitle(pending, names::get, deleted, pendingLabel, settledLabel, excludedLabel = "Ngoài báo cáo"),
        )
    }
}
