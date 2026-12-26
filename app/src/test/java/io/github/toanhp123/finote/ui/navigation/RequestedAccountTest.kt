package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RequestedAccountTest {
    private val requested = RequestedAccount()

    @Test
    fun `opens the tab and keeps the account for it`() {
        val stack = mutableListOf<NavKey>(Overview, Settings, AccountsSettings)

        openAccountTransactions(stack, requested, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions), stack)
        assertEquals("a", requested.take())
    }

    @Test
    fun `asked twice, the next visit shows every account`() {
        val stack = mutableListOf<NavKey>(Overview, Settings, AccountsSettings)
        openAccountTransactions(stack, requested, "a")
        requested.take()

        // The second tap of a double tap lands while the page is still fading.
        openAccountTransactions(stack, requested, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions), stack)
        assertNull(requested.take())
    }

    @Test
    fun `two taps on an account card ask once`() {
        val stack = mutableListOf<NavKey>(Overview)

        openAccountTransactions(stack, requested, "a")
        openAccountTransactions(stack, requested, "a")

        assertEquals(listOf<NavKey>(Overview, Transactions), stack)
        assertEquals("a", requested.take())
        assertNull(requested.take())
    }

    @Test
    fun `the account is taken once`() {
        requested.ask("a")

        assertEquals("a", requested.take())
        assertNull(requested.take())
    }
}
