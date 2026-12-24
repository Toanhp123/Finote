package io.github.toanhp123.finote.ui.settings.accountactions

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h900dp")
class AccountActionsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val intents = mutableListOf<AccountActionsIntent>()
    private val menuChanges = mutableListOf<AccountMenuRequest?>()
    private var state by mutableStateOf(AccountActionsState(today = LocalDate.of(2026, 12, 24)))
    private var menu by mutableStateOf<AccountMenuRequest?>(null)
    private var drawn: AccountActionsState? = null

    private val wallet =
        testAccount(id = "a", name = "Wallet", initialBalance = 1_234_000L)
            .copy(bankPackageName = "vcb", isInitialized = true)

    private fun card(balance: Long) =
        testAccount(id = "a", name = "Visa", initialBalance = balance, type = AccountType.CREDIT_CARD)
            .copy(bankPackageName = "vcb", isInitialized = true)

    private val mask = AccountIdentifier("vcb", IdentifierKind.ACCOUNT, "1234", "a")

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, Locale.US)

    private val maskRow get() =
        text(
            R.string.account_edit_identifier_row,
            text(R.string.account_edit_kind_account),
            "1234",
        )

    private fun opened(account: Account) = state.copy(accounts = listOf(account), openedId = account.id)

    /** The screen over [state]; [menuFor] asks for a menu from a row of its own, as the list does. */
    private fun show(menuFor: String? = null) {
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    val source = rememberMenuSource("Row")
                    Box(Modifier.size(48.dp).menuSource(source))
                    SideEffect { drawn = state }
                    LaunchedEffect(Unit) { if (menuFor != null) menu = AccountMenuRequest(menuFor, source) }
                    AccountActionsScreen(
                        state = state,
                        menu = menu,
                        onMenuChange = {
                            menuChanges += it
                            menu = it
                        },
                        onIntent = intents::add,
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    /** Draws [next] with the clock stopped: far enough to show it, not to end a leaving sheet. */
    private fun stepTo(next: AccountActionsState) {
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            state = next
            // The stopped clock needs the snapshot applied by hand to see the write.
            Snapshot.sendApplyNotifications()
        }
        repeat(STEP_FRAMES) { rule.mainClock.advanceTimeByFrame() }
        // Without this an assertion of what is still there would pass before anything changed.
        assertEquals(next, rule.runOnIdle { drawn })
    }

    private fun line(
        label: Int,
        value: String,
    ) = rule.onNode(hasText(text(label)) and hasText(value))

    private fun absent(vararg ids: Int) = ids.forEach { rule.onNodeWithText(text(it)).assertDoesNotExist() }

    @Test
    fun `the sheet shows the lines that have a value`() {
        state = opened(wallet).copy(identifiers = listOf(mask), bankNames = mapOf("vcb" to "Vietcombank"))
        show()

        rule.onNodeWithText("Wallet").assertIsDisplayed()
        rule.onNodeWithText(money(1_234_000)).assertIsDisplayed()
        line(R.string.account_edit_type, text(R.string.account_type_bank)).assertIsDisplayed()
        line(R.string.account_edit_bank_app, "Vietcombank").assertIsDisplayed()
        line(R.string.account_edit_identifiers, maskRow).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_edit)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.account_menu_view_transactions)).assertIsDisplayed()
        absent(
            R.string.account_edit_credit_limit,
            R.string.account_edit_primary,
            R.string.account_edit_exclude,
            R.string.account_detail_archived,
            R.string.accounts_ignored_label,
            R.string.account_detail_provisional,
            R.string.account_card_debt,
        )

        val primary = wallet.copy(isPrimary = true, isExcludedFromNetWorth = true, bankPackageName = "x.bank")
        state = opened(primary).copy(identifiers = emptyList())
        rule.onNodeWithText(text(R.string.account_edit_primary)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.account_edit_exclude)).assertIsDisplayed()
        // An app that is not in the list shows its package; without numbers their line is left out.
        line(R.string.account_edit_bank_app, "x.bank").assertIsDisplayed()
        absent(R.string.account_edit_identifiers)

        rule.onNodeWithText(text(R.string.action_edit)).performClick()
        rule.onNodeWithText(text(R.string.account_menu_view_transactions)).performClick()
        assertEquals(
            listOf(
                AccountActionsIntent.ActionPicked("a", AccountAction.EDIT),
                AccountActionsIntent.ViewTransactionsClicked,
            ),
            intents,
        )
    }

    @Test
    fun `a provisional account says where to set its balance`() {
        state = opened(wallet.copy(isInitialized = false))
        show()
        rule.onNodeWithText(text(R.string.account_detail_provisional)).assertIsDisplayed()

        state = opened(card(-500_000).copy(isInitialized = false))
        rule.onNodeWithText(text(R.string.account_detail_provisional_debt)).assertIsDisplayed()
        absent(R.string.account_detail_provisional)

        state = opened(wallet)
        absent(R.string.account_detail_provisional)

        state = opened(wallet.copy(isInitialized = false, isArchived = true))
        rule.onNodeWithText(text(R.string.account_detail_archived)).assertIsDisplayed()
        absent(R.string.account_detail_provisional)
    }

    @Test
    fun `a card shows its debt, an overpaid one its balance too`() {
        state = opened(card(-500_000))
        show()
        line(R.string.account_card_debt, money(500_000)).assertIsDisplayed()
        rule.onNodeWithText(money(-500_000)).assertDoesNotExist()

        state = opened(card(200_000))
        rule.onNodeWithText(money(200_000)).assertIsDisplayed()
        line(R.string.account_card_debt, money(0)).assertIsDisplayed()
    }

    @Test
    fun `a card without a limit and days shows only its debt`() {
        state = opened(card(-500_000))
        show()

        line(R.string.account_card_debt, money(500_000)).assertIsDisplayed()
        absent(
            R.string.account_card_available,
            R.string.account_card_used,
            R.string.account_card_next_statement,
            R.string.account_card_next_due,
            R.string.account_edit_credit_limit,
        )
    }

    @Test
    fun `a card shows its limit, use and next dates`() {
        state = opened(card(-500_000).copy(creditLimit = 10_000_000, statementDay = 20, dueDay = 5))
        show()

        line(R.string.account_card_available, money(9_500_000)).assertIsDisplayed()
        line(R.string.account_card_used, text(R.string.account_card_used_percent, 5)).assertIsDisplayed()
        line(R.string.account_card_next_statement, "01/20").assertIsDisplayed()
        line(R.string.account_card_next_due, "01/05").assertIsDisplayed()
        line(R.string.account_edit_credit_limit, money(10_000_000)).assertIsDisplayed()
    }

    @Test
    fun `an archived account has no transactions button`() {
        state = opened(wallet.copy(isArchived = true, isIgnored = true))
        show()

        rule.onNodeWithText(text(R.string.account_detail_archived)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.accounts_ignored_label)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_edit)).assertIsDisplayed()
        absent(R.string.account_menu_view_transactions)
    }

    @Test
    fun `the menu lists what the account allows, delete last`() {
        state = state.copy(accounts = listOf(wallet, wallet.copy(id = "b", name = "Other")))
        show(menuFor = "a")

        val tops =
            listOf(
                R.string.action_edit,
                R.string.account_edit_correct_balance,
                R.string.account_edit_star,
                R.string.accounts_merge_into,
                R.string.accounts_ignore_action,
                R.string.account_edit_archive,
                R.string.account_edit_delete,
            ).map {
                rule
                    .onNodeWithText(text(it))
                    .assertIsDisplayed()
                    .fetchSemanticsNode()
                    .positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
        absent(R.string.accounts_follow_again, R.string.account_edit_unarchive)
    }

    @Test
    fun `a picked item closes the menu and sends the action`() {
        state = state.copy(accounts = listOf(wallet))
        show(menuFor = "a")

        rule.onNodeWithText(text(R.string.account_edit_archive)).performClick()
        rule.waitForIdle()

        assertEquals(listOf<AccountMenuRequest?>(null), menuChanges)
        assertEquals(
            listOf<AccountActionsIntent>(AccountActionsIntent.ActionPicked("a", AccountAction.ARCHIVE)),
            intents,
        )
        absent(R.string.account_edit_archive)
    }

    @Test
    fun `the menu goes when its account goes`() {
        show(menuFor = "a")
        // Accounts not read yet: the request waits.
        assertEquals(emptyList<AccountMenuRequest?>(), menuChanges)

        state = state.copy(accounts = listOf(wallet))
        rule.onNodeWithText(text(R.string.account_edit_delete)).assertIsDisplayed()

        state = state.copy(accounts = emptyList())
        rule.waitForIdle()

        assertEquals(listOf<AccountMenuRequest?>(null), menuChanges)
        absent(R.string.account_edit_delete)
    }

    @Test
    fun `the menu button of the sheet opens the same menu`() {
        state = opened(wallet)
        show()

        rule.onNodeWithContentDescription(text(R.string.menu_open)).performClick()
        rule.waitForIdle()

        assertEquals("a", menu?.accountId)
        assertEquals(listOf<AccountActionsIntent>(AccountActionsIntent.MenuRequested("a")), intents)
        rule.onNodeWithText(text(R.string.account_edit_delete)).assertIsDisplayed()
    }

    @Test
    fun `the ignore dialog names the account`() {
        state = state.copy(accounts = listOf(wallet), question = AccountQuestion.Ignore("a", trashableCount = 0))
        show()
        rule.onNodeWithText(text(R.string.account_ignore_title, "Wallet")).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.accounts_ignore_confirm)).performClick()

        state = state.copy(question = AccountQuestion.Delete("a"))
        rule.onNodeWithText(text(R.string.account_delete_title, "Wallet")).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_delete)).performClick()

        assertEquals(
            listOf<AccountActionsIntent>(AccountActionsIntent.Confirmed, AccountActionsIntent.Confirmed),
            intents,
        )
    }

    @Test
    fun `no accounts yet shows a skeleton, a failure shows Retry`() {
        state = state.copy(openedId = "a")
        show()
        assertTrue(rule.onAllNodesWithTag(SKELETON_TAG).fetchSemanticsNodes().isNotEmpty())
        absent(R.string.action_retry, R.string.action_edit)

        state = state.copy(hasError = true)
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<AccountActionsIntent>(AccountActionsIntent.RetryClicked), intents)
    }

    @Test
    fun `a leaving sheet keeps its lines`() {
        state = opened(wallet).copy(identifiers = listOf(mask))
        show()

        // As the view model does: the sheet closes and its numbers are dropped at once.
        stepTo(state.copy(openedId = null, identifiers = emptyList()))
        line(R.string.account_edit_identifiers, maskRow).assertExists()

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Wallet").assertDoesNotExist()
    }

    @Test
    fun `a leaving sheet takes no tap`() {
        state = opened(wallet)
        show()

        stepTo(state.copy(openedId = null))
        rule.onNodeWithText(text(R.string.action_edit)).performSemanticsAction(SemanticsActions.OnClick)
        rule
            .onNodeWithContentDescription(text(R.string.menu_open))
            .performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(emptyList<AccountActionsIntent>(), intents)
        assertEquals(emptyList<AccountMenuRequest?>(), menuChanges)
    }

    @Test
    fun `an account not loaded yet never shows the last one`() {
        state = opened(wallet).copy(identifiers = listOf(mask))
        show()
        state = state.copy(openedId = null, identifiers = emptyList())
        rule.waitForIdle()

        state = state.copy(openedId = "new")
        rule.waitForIdle()
        rule.onNodeWithText("Wallet").assertDoesNotExist()
        rule.onNodeWithText(money(1_234_000)).assertDoesNotExist()
        absent(R.string.account_edit_identifiers, R.string.action_edit)

        // Closed while still a skeleton: the account of before does not come back on the way out.
        stepTo(state.copy(openedId = null))
        rule.onNodeWithText("Wallet").assertDoesNotExist()
    }

    @Test
    fun `a target picked keeps the list until the question opens`() {
        val other = wallet.copy(id = "b", name = "Other")
        state =
            state.copy(
                accounts = listOf(wallet, other),
                question = AccountQuestion.MergeTarget("a", listOf(other)),
            )
        show()

        rule.onNodeWithText("Other").performClick()
        rule.waitForIdle()
        assertEquals(listOf<AccountActionsIntent>(AccountActionsIntent.MergeTargetPicked("b")), intents)
        rule.onNodeWithText("Other").assertIsDisplayed()

        // The sheet slides out under the question, not gone at once.
        stepTo(state.copy(question = AccountQuestion.Merge(MergeQuestion(wallet, other, count = 2))))
        rule.onNodeWithText(text(R.string.accounts_merge_into)).assertExists()

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.accounts_merge_into)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.accounts_merge_dialog_title, "Wallet", "Other")).assertIsDisplayed()
    }

    @Test
    fun `the merge question tells Yes from Cancel`() {
        val other = wallet.copy(id = "b", name = "Other")
        state =
            state.copy(
                accounts = listOf(wallet, other),
                question = AccountQuestion.Merge(MergeQuestion(wallet, other, count = 2)),
            )
        show()

        rule.onNodeWithText(text(R.string.action_cancel)).performClick()
        assertEquals(listOf<AccountActionsIntent>(AccountActionsIntent.QuestionDismissed), intents)

        rule.onNodeWithText(text(R.string.accounts_merge_confirm)).performClick()
        assertEquals(AccountActionsIntent.Confirmed, intents.last())
    }

    @Test
    fun `the ignore question offers the trash option`() {
        state = state.copy(accounts = listOf(wallet), question = AccountQuestion.Ignore("a", trashableCount = 3))
        show()

        rule
            .onNodeWithText(context.resources.getQuantityString(R.plurals.accounts_ignore_trash, 3, 3))
            .performClick()

        assertEquals(listOf<AccountActionsIntent>(AccountActionsIntent.TrashToggled(true)), intents)
    }

    @Test
    fun `the correct balance sheet submits the typed balance`() {
        state = state.copy(accounts = listOf(wallet), question = AccountQuestion.Reconcile("a"))
        show()

        rule.onNodeWithText("5").performClick()
        rule.onNodeWithText(text(R.string.cash_entry_save)).performClick()
        rule.onNodeWithText(text(R.string.action_cancel)).performClick()

        assertEquals(
            listOf(AccountActionsIntent.ReconcileSubmitted(5), AccountActionsIntent.QuestionDismissed),
            intents,
        )
    }

    private companion object {
        const val STEP_FRAMES = 4
    }
}
