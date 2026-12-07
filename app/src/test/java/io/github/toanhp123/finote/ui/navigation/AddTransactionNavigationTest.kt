package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AddTransactionNavigationTest {
    @Test
    fun `tab bar stays visible under an add sheet over a tab`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions)

        openAddTransaction(stack, TransactionType.EXPENSE)

        assertEquals(AddTransaction(TransactionType.EXPENSE), stack.last())
        assertTrue(isTabBarVisible(stack))
    }

    @Test
    fun `second open is ignored while an editor is on top`() {
        val stack = mutableListOf<NavKey>(Overview)

        openAddTransaction(stack, TransactionType.EXPENSE)
        openAddTransaction(stack, TransactionType.TRANSFER)
        openEditor(stack, "t1")

        assertEquals(listOf(Overview, AddTransaction(TransactionType.EXPENSE)), stack)
        val other = mutableListOf<NavKey>(Overview, EditTransaction("t1"))
        openAddTransaction(other, TransactionType.EXPENSE)
        assertEquals(listOf(Overview, EditTransaction("t1")), other)
    }

    @Test
    fun `back closes the add sheet`() {
        val key = AddTransaction(TransactionType.EXPENSE)
        val stack = mutableListOf<NavKey>(Overview, key)

        closeEditor(stack, key)

        assertEquals(listOf<NavKey>(Overview), stack)
    }

    @Test
    fun `adjustment and refund are not addable types`() {
        assertThrows(IllegalArgumentException::class.java) { AddTransaction(TransactionType.ADJUSTMENT) }
        assertThrows(IllegalArgumentException::class.java) { AddTransaction(TransactionType.REFUND) }
    }
}
