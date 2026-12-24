package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionDetailNavigationTest {
    @Test
    fun `opening a detail twice keeps the first one`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions)

        openDetail(stack, "a")
        openDetail(stack, "b")

        assertEquals(listOf<NavKey>(Overview, Transactions, TransactionDetail("a")), stack)
    }

    @Test
    fun `an editor takes the place of the detail`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, TransactionDetail("a"))

        replaceEditor(stack, EditTransaction("a"))

        assertEquals(listOf<NavKey>(Overview, Transactions, EditTransaction("a")), stack)
    }

    @Test
    fun `closing the detail removes only a detail on top`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, TransactionDetail("a"))

        closeDetail(stack, "a")
        closeDetail(stack, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions), stack)
    }

    @Test
    fun `closing the detail leaves an editor alone`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, EditTransaction("a"))

        closeDetail(stack, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions, EditTransaction("a")), stack)
    }

    @Test
    fun `closing one row's detail leaves another's`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions, TransactionDetail("b"))

        closeDetail(stack, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions, TransactionDetail("b")), stack)
    }

    @Test
    fun `no editor stacks on a detail`() {
        val stack = mutableListOf<NavKey>(Overview, TransactionDetail("a"))

        openAddTransaction(stack, TransactionType.EXPENSE)

        assertEquals(listOf<NavKey>(Overview, TransactionDetail("a")), stack)
    }

    @Test
    fun `the tab bar stays under a detail`() {
        assertTrue(isTabBarVisible(listOf(Overview, Transactions, TransactionDetail("a"))))
        assertFalse(isTabBarVisible(listOf(Overview, Transactions, Search(), TransactionDetail("a"))))
    }

    @Test
    fun `a stored EditTransaction without the flag still reads`() {
        val key = Json.decodeFromString<EditTransaction>("""{"id":"a"}""")

        assertFalse(key.shouldStartOnCategory)
    }
}
