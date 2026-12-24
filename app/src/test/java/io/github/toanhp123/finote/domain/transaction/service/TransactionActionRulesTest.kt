package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction.CHANGE_CATEGORY
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction.DELETE
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction.EDIT
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction.RECORD_REFUND
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction.UNPAIR
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionActionRulesTest {
    private val spend = tx(TransactionType.EXPENSE, 100_000)
    private val income = tx(TransactionType.INCOME, 100_000)
    private val transfer = tx(TransactionType.TRANSFER, 100_000, to = B)
    private val refund = tx(TransactionType.REFUND, 40_000).copy(refundForTransactionId = "spend")
    private val adjustment =
        income.copy(type = TransactionType.ADJUSTMENT, adjustmentDirection = AdjustmentDirection.IN)

    private fun actions(
        row: Transaction,
        usable: Set<String> = setOf(A, B),
        refunds: List<Transaction> = emptyList(),
        original: Transaction? = null,
        paired: Boolean = false,
    ) = TransactionActionRules.actionsOf(row, usable, refunds, original, paired)

    @Test
    fun `an expense with room left can record a refund`() {
        val all = listOf(EDIT, CHANGE_CATEGORY, RECORD_REFUND, DELETE)
        assertEquals(all, actions(spend))
        assertEquals(all, actions(spend, refunds = listOf(refund)))
    }

    @Test
    fun `a fully refunded expense cannot record another refund`() {
        val full = listOf(refund.copy(amount = 100_000))
        assertEquals(listOf(EDIT, CHANGE_CATEGORY, DELETE), actions(spend, refunds = full))
    }

    @Test
    fun `an income changes its category`() {
        assertEquals(listOf(EDIT, CHANGE_CATEGORY, DELETE), actions(income))
    }

    @Test
    fun `a transfer by hand has no category`() {
        assertEquals(listOf(EDIT, DELETE), actions(transfer))
    }

    @Test
    fun `a row with paired originals can be split`() {
        assertEquals(listOf(EDIT, UNPAIR, DELETE), actions(transfer, paired = true))
        assertEquals(
            listOf(EDIT, CHANGE_CATEGORY, RECORD_REFUND, UNPAIR, DELETE),
            actions(spend, paired = true),
        )
    }

    @Test
    fun `a refund changes its category only without a live original`() {
        assertEquals(listOf(EDIT, DELETE), actions(refund, original = spend))
        assertEquals(listOf(EDIT, CHANGE_CATEGORY, DELETE), actions(refund))
    }

    @Test
    fun `an adjustment can only be deleted`() {
        assertEquals(listOf(DELETE), actions(adjustment))
    }

    @Test
    fun `a row on an account that is not usable has no action`() {
        listOf(spend, income, transfer, refund, adjustment).forEach {
            assertEquals(emptyList<Any>(), actions(it, usable = setOf(B), paired = true))
        }
        assertEquals(emptyList<Any>(), actions(transfer, usable = setOf(A)))
    }
}
