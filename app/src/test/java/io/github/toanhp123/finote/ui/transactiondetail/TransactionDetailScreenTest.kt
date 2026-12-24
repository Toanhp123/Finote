package io.github.toanhp123.finote.ui.transactiondetail

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionDetailScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val intents = mutableListOf<TransactionDetailIntent>()
    private val menus = mutableListOf<Pair<String, MenuSource>>()

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private val spend = tx(TransactionType.EXPENSE, 100_000).copy(id = "a")

    private fun show(
        row: Transaction = spend,
        actions: List<TransactionAction> = listOf(TransactionAction.EDIT, TransactionAction.DELETE),
        refundedTotal: Long = 0,
        source: SourceText? = null,
        original: Transaction? = null,
    ) {
        val state =
            TransactionDetailState(
                opened = OpenedTransaction(row, actions, refundedTotal, original),
                categoriesById = mapOf("food" to testCategory("food")),
                source = source,
            )
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    TransactionDetailScreen(
                        state = state,
                        onIntent = intents::add,
                        onDismissComplete = {},
                        onOpenMenu = { id, menuSource -> menus += id to menuSource },
                    )
                }
            }
        }
    }

    private fun menuButton() = rule.onNodeWithContentDescription(text(R.string.menu_open))

    private fun editButton() = rule.onNodeWithText(text(R.string.action_edit))

    private fun readOnlyLine() = rule.onNodeWithText(text(R.string.transaction_detail_read_only))

    @Test
    fun `a row on an archived account has no menu, no edit and says why`() {
        show(actions = emptyList())

        readOnlyLine().assertIsDisplayed()
        menuButton().assertDoesNotExist()
        editButton().assertDoesNotExist()
    }

    @Test
    fun `an adjustment has a menu and no edit`() {
        val row = spend.copy(type = TransactionType.ADJUSTMENT, adjustmentDirection = AdjustmentDirection.OUT)
        show(row = row, actions = listOf(TransactionAction.DELETE))

        menuButton().assertIsDisplayed()
        editButton().assertDoesNotExist()
        readOnlyLine().assertDoesNotExist()
    }

    @Test
    fun `the footer button sends edit`() {
        show()

        editButton().performClick()

        assertEquals(listOf<TransactionDetailIntent>(TransactionDetailIntent.EditClicked), intents)
    }

    @Test
    fun `the menu button reports a source that is not liftable`() {
        show()

        menuButton().performClick()

        val (id, source) = menus.single()
        assertEquals("a", id)
        assertFalse(source.isLiftable)
    }

    @Test
    fun `a spend shows what was refunded`() {
        show(refundedTotal = 40_000)

        val amount = formatMoney(40_000, MoneyKind.Neutral, context.resources.configuration.locales[0])
        rule.onNodeWithText(text(R.string.refund_refunded, amount)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the notification opens in place`() {
        show(source = SourceText("Bank alert", "Paid at a shop"))

        rule.onNodeWithText(text(R.string.cash_entry_source_expand)).performScrollTo().performClick()

        rule.onNodeWithText(text(R.string.cash_entry_source_collapse)).assertExists()
        rule.onNodeWithText("Paid at a shop").assertExists()
    }

    @Test
    fun `the whole notification shows once opened`() {
        val content = List(20) { "line $it" }.joinToString("\n")
        show(source = SourceText("Bank alert", content))

        rule.onNodeWithText(text(R.string.cash_entry_source_expand)).performScrollTo().performClick()

        val layouts = mutableListOf<TextLayoutResult>()
        rule
            .onNodeWithText(content, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(20, layouts.single().lineCount)
    }

    @Test
    fun `a transfer labels its amount as the amount, not by its type again`() {
        show(row = spend.copy(type = TransactionType.TRANSFER, toAccountId = "b"))

        rule.onNodeWithText(text(R.string.amount_label)).assertExists()
        rule.onAllNodesWithText(text(R.string.transactions_transfer)).assertCountEquals(1)
    }

    @Test
    fun `a spend with a category labels its amount by its type`() {
        show(row = spend.copy(categoryId = "food"))

        rule.onNodeWithText(text(R.string.cash_entry_expense)).assertExists()
        rule.onNodeWithText(text(R.string.amount_label)).assertDoesNotExist()
    }

    @Test
    fun `a refund names what it is for`() {
        show(
            row = spend.copy(type = TransactionType.REFUND, refundForTransactionId = "b"),
            original = spend.copy(id = "b", merchantName = "Demo Shop"),
        )

        rule.onNodeWithText(text(R.string.refund_for)).performScrollTo().assert(hasText("Demo Shop"))
    }

    @Test
    fun `an excluded row says it is out of reports`() {
        show(row = spend.copy(isExcludedFromAnalytics = true))

        rule.onNodeWithText(text(R.string.transactions_not_in_reports)).performScrollTo().assertIsDisplayed()
    }
}
