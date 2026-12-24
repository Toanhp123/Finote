package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsIntent
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsEffect
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountsEntryTest {
    private val backStack = mutableListOf<NavKey>(Settings, AccountsSettings)

    private fun intentsOf(event: AccountsSettingsEffect.PageEvent): List<AccountActionsIntent> {
        val intents = mutableListOf<AccountActionsIntent>()
        onAccountsEvent(event, backStack, intents::add)
        return intents
    }

    @Test
    fun `each list event reaches the actions`() {
        assertEquals(
            listOf(AccountActionsIntent.Opened("a")),
            intentsOf(AccountsSettingsEffect.ShowAccount("a")),
        )
        assertEquals(
            listOf(AccountActionsIntent.MergeSuggested("a", "b")),
            intentsOf(AccountsSettingsEffect.ReviewMerge("a", "b")),
        )
        assertEquals(listOf(AccountActionsIntent.ListLeft), intentsOf(AccountsSettingsEffect.ReorderStarted))
        assertEquals(listOf(AccountActionsIntent.Resumed), intentsOf(AccountsSettingsEffect.ReloadRequested))
        assertEquals(listOf(Settings, AccountsSettings), backStack)
    }

    @Test
    fun `a new account leaves the list first`() {
        assertEquals(listOf(AccountActionsIntent.ListLeft), intentsOf(AccountsSettingsEffect.CreateAccount))
        assertEquals(listOf(Settings, AccountsSettings, EditAccount()), backStack)
    }
}
