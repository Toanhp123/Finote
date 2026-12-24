package io.github.toanhp123.finote.ui.settings.accountedit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.logic.NewAccountDraft
import io.github.toanhp123.finote.ui.settings.accountedit.logic.toDraft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class AccountEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private val intents = mutableListOf<AccountEditIntent>()

    private fun show(state: AccountEditState) {
        rule.setContent {
            FinoteTheme { AccountEditScreen(state = state, onIntent = { intents += it }, onBack = {}) }
        }
    }

    @Test
    fun `a load error shows the error state with the top bar, and no form or Save`() {
        show(AccountEditState(hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The top bar stays so Back works; the title is the edit one because nothing is known to be a create.
        rule.onNodeWithText(text(R.string.account_edit_title_edit)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.account_edit_name)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
    }

    @Test
    fun `Retry in the error state sends RetryClicked`() {
        show(AccountEditState(hasError = true))

        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<AccountEditIntent>(AccountEditIntent.RetryClicked), intents)
    }

    @Test
    fun `loading shows field skeleton blocks and no footer`() {
        show(AccountEditState())

        // The top bar stays; one block stands for each field; Save and the error state are absent.
        rule.onNodeWithText(text(R.string.account_edit_title_edit)).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(FIELD_BLOCKS)
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    private fun typeInto(
        label: Int,
        value: String,
    ) = rule
        .onNode(hasSetTextAction() and hasAnySibling(hasText(text(label))), useUnmergedTree = true)
        .performScrollTo()
        .performTextInput(value)

    private val lastDraft get() = (intents.last() as AccountEditIntent.DraftChanged).draft

    @Test
    fun `the debt and limit fields of a new card draft a negative balance and a positive limit`() {
        show(AccountEditState(draft = NewAccountDraft.copy(type = AccountType.CREDIT_CARD)))

        typeInto(R.string.account_edit_debt_now, "500000")
        assertEquals(-500_000L, lastDraft.startBalance)

        typeInto(R.string.account_edit_credit_limit, "20000000")
        assertEquals(20_000_000L, lastDraft.creditLimit)

        typeInto(R.string.account_edit_due_day, "153")
        assertEquals(15, lastDraft.dueDay)
    }

    private fun editing(stored: Account) = AccountEditState(draft = stored.toDraft(), stored = stored)

    private val bankCard =
        testAccount(type = AccountType.CREDIT_CARD, initialBalance = -1_000L)
            .copy(bankPackageName = "vcb", creditLimit = 20_000_000L, isInitialized = true)

    @Test
    fun `an existing account shows its fields and numbers only`() {
        val moved =
            listOf(
                R.string.account_edit_correct_balance,
                R.string.account_edit_star,
                R.string.account_edit_primary,
                R.string.accounts_merge_into,
                R.string.accounts_ignore_action,
                R.string.accounts_follow_again,
                R.string.account_edit_archive,
                R.string.account_edit_unarchive,
                R.string.account_edit_delete,
                R.string.account_card_debt,
                R.string.account_card_available,
            )
        var state by mutableStateOf(editing(bankCard))
        rule.setContent { FinoteTheme { AccountEditScreen(state = state, onIntent = {}, onBack = {}) } }

        // The old form drew some of them only for a primary, an archived or an ignored account.
        listOf(bankCard, bankCard.copy(isPrimary = true), bankCard.copy(isArchived = true, isIgnored = true)).forEach {
            state = editing(it)
            rule.onNodeWithText(text(R.string.account_edit_name)).assertExists()
            rule.onNodeWithText(text(R.string.account_edit_identifiers)).assertExists()
            moved.forEach { label -> rule.onNodeWithText(text(label)).assertDoesNotExist() }
        }
    }

    @Test
    fun `an archived account says how to change its numbers`() {
        var state by mutableStateOf(editing(bankCard.copy(isArchived = true)))
        rule.setContent { FinoteTheme { AccountEditScreen(state = state, onIntent = {}, onBack = {}) } }

        rule.onNodeWithText(text(R.string.account_edit_archived_hint)).assertExists()

        state = editing(bankCard)
        rule.onNodeWithText(text(R.string.account_edit_archived_hint)).assertDoesNotExist()

        // Without a bank app there are no numbers to change: the bank hint stands alone.
        state = editing(bankCard.copy(isArchived = true, bankPackageName = null))
        rule.onNodeWithText(text(R.string.account_edit_identifiers_need_bank)).assertExists()
        rule.onNodeWithText(text(R.string.account_edit_archived_hint)).assertDoesNotExist()
    }

    private companion object {
        const val FIELD_BLOCKS = 4
    }
}
