package io.github.toanhp123.finote.ui.transactions.logic

import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.cashentry.logic.AmountExpression
import io.github.toanhp123.finote.ui.cashentry.logic.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReconcileInputTest {
    @Test
    fun `card reconcile of 1200000 books the card to minus 1200000`() {
        assertEquals(-1_200_000L, reconcileBalance(1_200_000L, AccountType.CREDIT_CARD))
    }

    @Test
    fun `card reconcile shows a difference of 0 when the debt matches`() {
        assertEquals(0L, reconcileDifference(1_200_000L, -1_200_000L, AccountType.CREDIT_CARD))
    }

    @Test
    fun `card reconcile of a higher debt shows a positive difference`() {
        val card = AccountType.CREDIT_CARD
        assertEquals(100_000L, reconcileDifference(1_300_000L, -1_200_000L, card))
        assertEquals(-100_000L, reconcileDifference(1_100_000L, -1_200_000L, card))
    }

    @Test
    fun `card reconcile of 0 minus 200000 books plus 200000`() {
        // The keypad cannot start with a minus, so an overpaid card is typed as 0−200000.
        val typed = AmountExpression.evaluate("0\u2212200000").valueOrNull()

        assertEquals(200_000L, reconcileBalance(typed, AccountType.CREDIT_CARD))
        assertEquals(-200_000L, reconcileDifference(typed, 0L, AccountType.CREDIT_CARD))
        // Zero debt is a real figure, not an empty field.
        assertEquals(0L, reconcileBalance(AmountExpression.evaluate("0").valueOrNull(), AccountType.CREDIT_CARD))
    }

    @Test
    fun `bank reconcile is unchanged`() {
        listOf(AccountType.BANK, AccountType.CASH).forEach { type ->
            assertEquals(1_300_000L, reconcileBalance(1_300_000L, type))
            assertEquals(-200_000L, reconcileBalance(-200_000L, type))
            assertEquals(100_000L, reconcileDifference(1_300_000L, 1_200_000L, type))
            assertEquals(-100_000L, reconcileDifference(1_100_000L, 1_200_000L, type))
        }
    }

    @Test
    fun `no typed value or a figure out of Long range gives nothing`() {
        val card = AccountType.CREDIT_CARD
        assertNull(reconcileBalance(null, card))
        assertNull(reconcileDifference(null, -1L, card))
        // Long.MIN_VALUE has no negation.
        assertNull(reconcileBalance(Long.MIN_VALUE, card))
        assertNull(reconcileDifference(Long.MIN_VALUE, 0L, card))
        assertNull(reconcileDifference(Long.MAX_VALUE, -1L, AccountType.BANK))
    }
}
