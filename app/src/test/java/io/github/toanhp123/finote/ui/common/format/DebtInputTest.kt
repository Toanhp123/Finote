package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.account.model.AccountType
import org.junit.Assert.assertEquals
import org.junit.Test

class DebtInputTest {
    @Test
    fun `a card field holds the debt, any other field the balance`() {
        val card = AccountType.CREDIT_CARD
        assertEquals(-500_000L, balanceFromInput(500_000L, card))
        assertEquals(0L, balanceFromInput(0L, card))
        // An overpaid card: the debt is negative, the balance positive.
        assertEquals(50_000L, balanceFromInput(-50_000L, card))
        assertEquals(500_000L, inputFromBalance(-500_000L, card))
        assertEquals(-50_000L, inputFromBalance(50_000L, card))
        assertEquals(500_000L, balanceFromInput(500_000L, AccountType.BANK))
        assertEquals(-5L, inputFromBalance(-5L, AccountType.BANK))
    }
}
