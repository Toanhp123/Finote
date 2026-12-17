package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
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
}
