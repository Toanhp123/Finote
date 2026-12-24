package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavEditorsTest {
    @Test
    fun `replace editor swaps the top editor`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, EditTransaction("a"))

        replaceEditor(stack, RecordRefund("a"))

        assertEquals(listOf<NavKey>(Overview, Transactions, RecordRefund("a")), stack)
    }

    @Test
    fun `replace editor adds when no editor is on top`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions)

        replaceEditor(stack, EditTransaction("a"))

        assertEquals(listOf<NavKey>(Overview, Transactions, EditTransaction("a")), stack)
    }

    @Test
    fun `replace editor ignores the same key`() {
        val stack = mutableListOf<NavKey>(Overview, EditTransaction("a"))

        replaceEditor(stack, EditTransaction("a"))

        assertEquals(listOf<NavKey>(Overview, EditTransaction("a")), stack)
    }

    @Test
    fun `double tap on record refund opens one editor`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, EditTransaction("a"))

        replaceEditor(stack, RecordRefund("a"))
        replaceEditor(stack, RecordRefund("a"))
        openDetail(stack, "b")

        assertEquals(listOf<NavKey>(Overview, Transactions, RecordRefund("a")), stack)
    }

    @Test
    fun `the tab bar stays under a refund sheet and back returns under it`() {
        val key = RecordRefund("a")
        val stack = mutableListOf<NavKey>(Overview, Transactions, key)

        assertTrue(isTabBarVisible(stack))
        closeEditor(stack, key)

        assertEquals(listOf<NavKey>(Overview, Transactions), stack)
    }
}
