package io.github.toanhp123.finote.ui.cashentry

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import io.github.toanhp123.finote.ui.cashentry.logic.toEdit
import io.github.toanhp123.finote.ui.cashentry.logic.toFields
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

// The refund parts of the sheet: what shows, what is off, and the intent each tap sends. Made-up merchants and amounts.
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w400dp-h2000dp")
class CashEntryRefundScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val intents = mutableListOf<CashEntryIntent>()

    private fun string(id: Int) = context.getString(id)

    private val cash = testAccount("cash", "Cash")
    private val food = testCategory("food", "Food")
    private val original = RefundLinkUi("o1", 120_000, 1_741_003_200_000, "Highlands", "", "Food", null, cash.id)
    private val second = RefundLinkUi("o2", 55_000, 1_741_003_200_000, null, "Lunch", "Food", null, cash.id)

    private fun base() =
        CashEntryState(
            date = LocalDate.of(2026, 11, 15),
            isToday = false,
            expression = "35000",
            result = AmountResult.Ok(35_000),
            accounts = listOf(cash),
            selectedAccountId = cash.id,
            categories = listOf(food),
            selectedCategoryIds = mapOf(TransactionType.EXPENSE to food.id, TransactionType.REFUND to food.id),
        )

    private fun spend() = base().copy(isEditing = true, storedType = TransactionType.EXPENSE, storedAmount = 35_000)

    private fun editedRefund() =
        base().copy(isEditing = true, type = TransactionType.REFUND, storedType = TransactionType.REFUND)

    private fun dirty(state: CashEntryState) =
        state.copy(loadedEdit = state.toFields()?.let { state.toEdit(it).copy(note = "Stored note") })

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

    private fun linkLine() = rule.onNode(hasContentDescription(string(R.string.refund_for), substring = true))

    @Test
    fun `record refund on a clean spend sends its intent`() {
        show(spend())

        rule.onNodeWithText(string(R.string.refund_record)).assertIsEnabled().performClick()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.RecordRefundClicked), intents)
    }

    @Test
    fun `record refund is off with a hint while the form has unsaved changes`() {
        show(dirty(spend()))

        rule.onNodeWithText(string(R.string.refund_record)).assertIsNotEnabled()
        rule.onNodeWithText(string(R.string.refund_save_first)).assertExists()
    }

    @Test
    fun `a spend with refunds shows the refunded total and opens the list`() {
        show(spend().copy(linkedRefunds = listOf(second), refundedTotal = 55_000))

        rule.onNode(hasText(string(R.string.refund_refunded).substringBefore("%"), substring = true)).performClick()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.RefundedTotalClicked), intents)
    }

    @Test
    fun `this is a refund on a stored income opens the picker`() {
        show(base().copy(type = TransactionType.INCOME, isEditing = true, storedType = TransactionType.INCOME))

        rule.onNodeWithText(string(R.string.refund_this_is)).performClick()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.ThisIsRefundClicked), intents)
    }

    @Test
    fun `a refund has no type switch, a read-only label and still the trash button`() {
        show(editedRefund())

        rule.onNodeWithText(string(R.string.refund_label)).assertExists()
        rule.onAllNodesWithText(string(R.string.cash_entry_expense)).assertCountEquals(0)
        rule.onAllNodesWithText(string(R.string.cash_entry_transfer)).assertCountEquals(0)
        rule.onNodeWithContentDescription(string(R.string.cash_entry_delete_cd)).assertExists()
    }

    @Test
    fun `a from-log refund shows the label and none of the refund actions`() {
        show(base().copy(type = TransactionType.REFUND, sourceText = SourceText("Card refund", "Refund at Cafe")))

        rule.onNodeWithText(string(R.string.refund_label)).assertExists()
        rule.onAllNodesWithText(string(R.string.refund_not)).assertCountEquals(0)
        rule.onAllNodesWithText(string(R.string.refund_for)).assertCountEquals(0)
    }

    @Test
    fun `a linked edited refund opens its original and offers change, unlink and not a refund`() {
        show(editedRefund().copy(refundLink = original))

        linkLine().assertHasClickAction().performClick()
        rule.onNodeWithText(string(R.string.refund_change)).performClick()
        rule.onNodeWithText(string(R.string.refund_unlink)).performClick()
        rule.onNodeWithText(string(R.string.refund_not)).performClick()

        assertEquals(
            listOf(
                CashEntryIntent.RefundLinkClicked,
                CashEntryIntent.ChangeRefundLinkClicked,
                CashEntryIntent.UnlinkRefundClicked,
                CashEntryIntent.NotRefundClicked,
            ),
            intents,
        )
    }

    @Test
    fun `the link line of an original on an unusable account is read-only and the actions stay`() {
        show(editedRefund().copy(refundLink = original.copy(accountId = "archived")))

        linkLine().assertHasNoClickAction()
        rule.onAllNodesWithText(string(R.string.refund_save_first)).assertCountEquals(0)
        rule.onNodeWithText(string(R.string.refund_change)).assertIsEnabled()
    }

    @Test
    fun `the link line of a refund is off with a hint while the form has unsaved changes`() {
        show(dirty(editedRefund().copy(refundLink = original)))

        linkLine().assertIsNotEnabled()
        rule.onNodeWithText(string(R.string.refund_save_first)).assertExists()
    }

    @Test
    fun `an unlinked edited refund offers to link and no unlink`() {
        show(dirty(editedRefund()))

        linkLine().assertIsEnabled().performClick()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.RefundLinkClicked), intents)
        rule.onAllNodesWithText(string(R.string.refund_unlink)).assertCountEquals(0)
        rule.onNodeWithText(string(R.string.refund_not)).assertExists()
    }

    @Test
    fun `refund mode shows the original read-only, no actions and a read-only category`() {
        show(base().copy(type = TransactionType.REFUND, isRefundMode = true, refundLink = original))

        linkLine().assertHasNoClickAction()
        rule.onAllNodesWithText(string(R.string.refund_not)).assertCountEquals(0)
        rule
            .onNode(hasContentDescription(string(R.string.cash_entry_category), substring = true))
            .assertHasNoClickAction()
    }

    @Test
    fun `a linked refund has a read-only category and an unlinked one can pick`() {
        show(editedRefund().copy(refundLink = original))
        rule
            .onNode(hasContentDescription(string(R.string.cash_entry_category), substring = true))
            .assertHasNoClickAction()
    }

    @Test
    fun `an unlinked refund has a category to pick`() {
        show(editedRefund())
        rule
            .onNode(hasContentDescription(string(R.string.cash_entry_category), substring = true))
            .assertHasClickAction()
    }

    @Test
    fun `the picker shows no original first and picks a candidate`() {
        show(
            base().copy(
                type = TransactionType.INCOME,
                isEditing = true,
                storedType = TransactionType.INCOME,
                page = CashEntryPage.REFUND_PICKER,
                refundCandidates = listOf(original, second),
            ),
        )

        rule.onNodeWithText("Highlands").performClick()
        rule.onNodeWithText(string(R.string.refund_no_original)).performClick()

        assertEquals(
            listOf(CashEntryIntent.RefundOriginalPicked("o1"), CashEntryIntent.RefundOriginalPicked(null)),
            intents,
        )
    }

    @Test
    fun `the picker keeps no original while the candidates load`() {
        show(
            base().copy(
                type = TransactionType.INCOME,
                isEditing = true,
                storedType = TransactionType.INCOME,
                page = CashEntryPage.REFUND_PICKER,
                refundCandidates = null,
            ),
        )

        rule.onNodeWithText(string(R.string.refund_no_original)).assertHasClickAction()
        rule.onAllNodesWithText("Highlands").assertCountEquals(0)
    }

    @Test
    fun `a row of the refunded list opens that refund`() {
        show(spend().copy(page = CashEntryPage.REFUND_LIST, linkedRefunds = listOf(second), refundedTotal = 55_000))

        rule.onNodeWithText("Lunch").performClick()

        assertEquals(listOf<CashEntryIntent>(CashEntryIntent.LinkedRefundClicked("o2")), intents)
    }

    @Test
    fun `a row of the refunded list on an unusable account does not open`() {
        show(
            spend().copy(
                page = CashEntryPage.REFUND_LIST,
                linkedRefunds = listOf(second.copy(accountId = "archived")),
                refundedTotal = 55_000,
            ),
        )

        rule.onNodeWithText("Lunch").assertHasNoClickAction()
        rule.onAllNodesWithText(string(R.string.refund_save_first)).assertCountEquals(0)
    }

    @Test
    fun `the refunded list is off with a hint while the form has unsaved changes`() {
        show(
            dirty(
                spend().copy(page = CashEntryPage.REFUND_LIST, linkedRefunds = listOf(second), refundedTotal = 55_000),
            ),
        )

        rule.onNodeWithText("Lunch").assertHasNoClickAction()
        rule.onNodeWithText(string(R.string.refund_save_first)).assertExists()
    }

    @Test
    fun `a refund above the room says how much room is left`() {
        show(
            editedRefund().copy(saveError = CashEntrySaveError.REFUND_ROOM, saveErrorRoom = 25_000),
        )

        val prefix = context.getString(R.string.refund_error_room, "|").substringBefore("|")
        rule.onNode(hasText(prefix, substring = true)).assertExists()
    }
}
