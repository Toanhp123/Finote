package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.adjustment
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionOpenRuleTest {
    private val transfer = tx(TransactionType.TRANSFER, 10_000, account = A, to = B)

    @Test
    fun `a row is openable when its source is live`() {
        assertTrue(tx(TransactionType.EXPENSE, 10_000, account = A).isOpenable(setOf(A)))
        assertFalse(tx(TransactionType.EXPENSE, 10_000, account = A).isOpenable(setOf(B)))
    }

    @Test
    fun `a transfer needs both ends live`() {
        assertTrue(transfer.isOpenable(setOf(A, B)))
        assertFalse(transfer.isOpenable(setOf(A)))
        assertFalse(transfer.isOpenable(setOf(B)))
    }

    @Test
    fun `a spend, an income, a refund and a transfer are swipeable`() {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.REFUND).forEach {
            assertTrue(it.name, tx(it, 10_000, account = A).isSwipeable(setOf(A)))
        }
        assertTrue(transfer.isSwipeable(setOf(A, B)))
    }

    @Test
    fun `an adjustment is not swipeable`() {
        assertFalse(adjustment(AdjustmentDirection.OUT, 10_000).isSwipeable(setOf(A)))
    }

    @Test
    fun `a row on an unusable account is not swipeable`() {
        assertFalse(tx(TransactionType.EXPENSE, 10_000, account = A).isSwipeable(setOf(B)))
        assertFalse(transfer.isSwipeable(setOf(B)))
        assertFalse(transfer.isSwipeable(setOf(A)))
    }
}
