package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_BUDGET
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_RECURRING
import io.github.toanhp123.finote.ui.common.notification.OpenTabRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetNavigationTest {
    @Test
    fun `the budget editor opens over Overview and closes back to it`() {
        val stack = mutableListOf<NavKey>(Overview)

        openBudgetEditor(stack)
        assertEquals(listOf(Overview, EditBudget(null)), stack)
        assertTrue(isTabBarVisible(stack))

        closeBudgetEditor(stack, EditBudget(null))
        assertEquals(listOf<NavKey>(Overview), stack)
    }

    @Test
    fun `a double tap on set budget opens one editor over Overview`() {
        val stack = mutableListOf<NavKey>(Overview)

        openBudgetEditor(stack)
        openBudgetEditor(stack)

        assertEquals(listOf(Overview, EditBudget(null)), stack)
    }

    @Test
    fun `the budget link switches to the Budget tab`() {
        val stack = mutableListOf<NavKey>(Overview)

        selectTab(stack, Budget)

        assertEquals(Budget, currentTab(stack))
    }

    private fun tapRecurring(
        vararg keys: NavKey,
        isReplaced: Boolean = true,
    ): List<NavKey> {
        val stack = keys.toMutableList()
        assertEquals(isReplaced, openTabFromAlert(stack, OPEN_TAB_RECURRING))
        return stack
    }

    @Test
    fun `a budget tap replaces the stack with the Budget tab`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions)

        assertTrue(openTabFromAlert(stack, OPEN_TAB_BUDGET))

        assertEquals(listOf(Overview, Budget), stack)
    }

    private val recurringStack = listOf(Overview, Settings, RecurringSettings)

    @Test
    fun `a recurring tap from an empty stack opens Recurring above Settings`() {
        assertEquals(recurringStack, tapRecurring())
    }

    @Test
    fun `a recurring tap closes an open sheet`() {
        assertEquals(recurringStack, tapRecurring(Overview, Transactions, EditTransaction("t1")))
    }

    @Test
    fun `a recurring tap does nothing during onboarding setup`() {
        val setup = Setup(isFromOnboarding = true)

        assertEquals(listOf<NavKey>(setup), tapRecurring(setup, isReplaced = false))
    }

    @Test
    fun `a recurring tap does nothing when Recurring is on top`() {
        val stack = tapRecurring(Overview, RecurringSettings, isReplaced = false)

        assertEquals(listOf(Overview, RecurringSettings), stack)
    }

    @Test
    fun `each tap is a new request, also for the same target`() {
        assertNotEquals(OpenTabRequest(OPEN_TAB_RECURRING), OpenTabRequest(OPEN_TAB_RECURRING))
    }

    @Test
    fun `an unknown target does nothing`() {
        val stack = mutableListOf<NavKey>(Overview, Transactions)

        assertFalse(openTabFromAlert(stack, "settings"))

        assertEquals(listOf(Overview, Transactions), stack)
    }
}
