package io.github.toanhp123.finote.ui.cashentry

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

// Guard tests for the cash entry form: they pass before and after a restyle. A tall window keeps the whole page drawn.
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w400dp-h2000dp")
class CashEntryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val intents = mutableListOf<CashEntryIntent>()

    private fun string(id: Int) = context.getString(id)

    private val cash = testAccount("cash", "Cash")
    private val bank = testAccount("bank", "Bank")
    private val food = testCategory("food", "Food")

    private fun base() =
        CashEntryState(
            date = LocalDate.of(2026, 11, 15),
            isToday = false,
            expression = "20000+15000",
            result = AmountResult.Ok(35_000),
            accounts = listOf(cash, bank),
            selectedAccountId = cash.id,
            categories = listOf(food),
            selectedCategoryIds = mapOf(TransactionType.EXPENSE to food.id),
        )

    private fun show(state: CashEntryState) {
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    CashEntryScreen(state = state, onIntent = { intents += it }, onPageClose = {})
                }
            }
        }
        rule.waitForIdle()
    }

    private fun cell(label: Int) = rule.onNode(hasContentDescription(string(label), substring = true))

    private fun assertText(id: Int) = rule.onNodeWithText(string(id)).assertExists()

    private fun assertSelectors() {
        listOf(R.string.cash_entry_account, R.string.cash_entry_date, R.string.cash_entry_note, R.string.tag_label)
            .forEach { cell(it).assertExists() }
    }

    @Test
    fun `source block still expands and collapses on tap`() {
        show(base().copy(sourceText = SourceText("Card spend", "Payment at Cafe")))

        assertText(R.string.cash_entry_source_expand)
        assertSourceState(R.string.cash_entry_source_collapsed)
        rule.onNodeWithText(string(R.string.cash_entry_source_expand)).performClick()
        rule.waitForIdle()
        assertText(R.string.cash_entry_source_collapse)
        assertSourceState(R.string.cash_entry_source_expanded)
        rule.onAllNodesWithText(string(R.string.cash_entry_source_expand)).assertCountEquals(0)

        rule.onNodeWithText(string(R.string.cash_entry_source_collapse)).performClick()
        rule.waitForIdle()
        assertText(R.string.cash_entry_source_expand)
        assertSourceState(R.string.cash_entry_source_collapsed)
        rule.onAllNodesWithText(string(R.string.cash_entry_source_collapse)).assertCountEquals(0)
    }

    // The block is one button; a screen reader hears whether it is open.
    private fun assertSourceState(id: Int) =
        rule
            .onNode(hasClickAction() and hasText(string(R.string.cash_entry_source_title)))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(id)))

    @Test
    fun `covered notice dismiss still works`() {
        show(base().copy(sourceText = SourceText("Card spend", "Payment at Cafe"), isCoveredNotice = true))

        rule.onNodeWithText(string(R.string.cash_entry_covered_text)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.inbox_action_dismiss)).performClick()
        rule.waitForIdle()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.DismissFromCovered), intents)
    }

    @Test
    fun `create form keeps its fields`() {
        show(base())

        listOf(R.string.cash_entry_expense, R.string.cash_entry_income, R.string.cash_entry_transfer)
            .forEach { assertText(it) }
        rule.onNodeWithText("20000+15000").assertExists()
        assertSelectors()
        cell(R.string.cash_entry_category).assertExists()
        // Only an edited expense offers the reimbursement choice.
        rule.onAllNodesWithText(string(R.string.reimbursement_title)).assertCountEquals(0)
    }

    @Test
    fun `an edited expense keeps the reimbursement choice`() {
        show(base().copy(isEditing = true))

        assertText(R.string.reimbursement_title)
        rule.onNodeWithContentDescription(string(R.string.cash_entry_delete_cd)).assertExists()
    }

    @Test
    fun `transfer form keeps destination and fee`() {
        show(base().copy(type = TransactionType.TRANSFER, destinationId = bank.id, fee = 1_100))

        cell(R.string.cash_entry_to_account).assertExists()
        cell(R.string.cash_entry_fee).assertExists()
        cell(R.string.cash_entry_category).assertDoesNotExist()
        assertSelectors()
    }

    @Test
    fun `edit form keeps unpair and delete`() {
        show(
            base().copy(
                isEditing = true,
                isAutoPaired = true,
                type = TransactionType.TRANSFER,
                destinationId = bank.id,
            ),
        )

        rule.onNodeWithContentDescription(string(R.string.cash_entry_delete_cd)).performClick()
        rule.onNodeWithText(string(R.string.cash_entry_unpair)).performClick()
        rule.waitForIdle()

        assertEquals(listOf(CashEntryIntent.DeleteClicked, CashEntryIntent.UnpairClicked), intents)
    }
}
