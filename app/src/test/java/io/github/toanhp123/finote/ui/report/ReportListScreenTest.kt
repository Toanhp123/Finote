package io.github.toanhp123.finote.ui.report

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.report.logic.byDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

// Vietnamese, so the amounts read "3.300" and not "3,300".
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class ReportListScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 7)

    private fun row(
        id: String,
        date: LocalDate,
        amount: Long = 10_000,
    ) = ReportRow(
        tx(TransactionType.EXPENSE, amount, at = date.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli())
            .copy(id = id),
        amount,
    )

    private fun state(
        vararg rows: ReportRow,
        total: Long = rows.sumOf { it.amount },
    ) = ReportListState(
        isLoading = false,
        today = today,
        month = YearMonth.from(today),
        filter = ReportFilter.AllSpending,
        rows = rows.toList(),
        days = rows.toList().byDay(ZoneOffset.UTC),
        total = total,
    )

    private fun show(
        state: ReportListState,
        fontScale: Float = 1f,
        rowActions: TransactionRowActions = TransactionRowActions(),
    ) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            FinoteTheme {
                ReportListScreen(state = state, onIntent = {}, onBack = {}, rowActions = rowActions)
            }
        }
    }

    private fun uncategorized() = rule.onNodeWithText(context.getString(R.string.transactions_uncategorized))

    @Test
    fun `a row on an archived account opens on tap and has no long click`() {
        val intents = mutableListOf<ReportListIntent>()
        // No openable account: the row's one is archived.
        val shown = state(row("a", today))
        rule.setContent { FinoteTheme { ReportListScreen(state = shown, onIntent = { intents += it }, onBack = {}) } }

        rule
            .onNodeWithText(context.getString(R.string.transactions_uncategorized))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
            .performClick()

        assertEquals(listOf<ReportListIntent>(ReportListIntent.RowClicked("a")), intents)
    }

    @Test
    fun `a long press reports the row`() {
        val pressed = mutableListOf<String>()
        val shown = state(row("a", today)).copy(openableAccountIds = setOf(row("a", today).transaction.accountId))
        show(shown, rowActions = TransactionRowActions(onOpenMenu = { id, _ -> pressed += id }))

        uncategorized().performTouchInput { longClick() }

        assertEquals(listOf("a"), pressed)
    }

    @Test
    fun `a swipe deletes the row`() {
        val swiped = mutableListOf<String>()
        val shown = state(row("a", today)).copy(openableAccountIds = setOf(row("a", today).transaction.accountId))
        show(shown, rowActions = TransactionRowActions(onDelete = { id, _ -> swiped += id }))

        uncategorized().performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(listOf("a"), swiped)
    }

    @Test
    fun `a row on an archived account does not swipe`() {
        val swiped = mutableListOf<String>()
        show(state(row("a", today)), rowActions = TransactionRowActions(onDelete = { id, _ -> swiped += id }))

        uncategorized().performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), swiped)
    }

    // The row shows the fee, but it is the whole transfer: a swipe would delete the transfer.
    @Test
    fun `a fee row has a menu and no swipe`() = assertFeeRowDoesNotSwipe(ReportFilter.TransferFees)

    @Test
    fun `a fee row among all spending has a menu and no swipe`() = assertFeeRowDoesNotSwipe(ReportFilter.AllSpending)

    private fun assertFeeRowDoesNotSwipe(filter: ReportFilter) {
        val pressed = mutableListOf<String>()
        val swiped = mutableListOf<String>()
        val fee = tx(TransactionType.TRANSFER, 500_000, fee = 3_300, to = B, at = 0).copy(id = "t")
        val shown =
            state(ReportRow(fee, 3_300)).copy(
                filter = filter,
                openableAccountIds = setOf(fee.accountId, B),
            )
        show(shown, rowActions = TransactionRowActions({ id, _ -> pressed += id }, { id, _ -> swiped += id }))
        val row = rule.onNodeWithText(context.getString(R.string.transactions_transfer))

        row.performTouchInput { swipeLeft() }
        rule.waitForIdle()
        row.performTouchInput { longClick() }

        assertEquals(emptyList<String>(), swiped)
        assertEquals(listOf("t"), pressed)
    }

    @Test
    fun `today and yesterday headers`() {
        show(state(row("a", today), row("b", today.minusDays(1))))

        rule.onNodeWithText(context.getString(R.string.transactions_today)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.transactions_yesterday)).assertIsDisplayed()
    }

    @Test
    fun `report row shows the report amount`() {
        // A fee row: the transfer moved 500.000, the report counts its 3.300 fee.
        val fee = tx(TransactionType.TRANSFER, 500_000, fee = 3_300, to = B, at = 0).copy(id = "t")
        show(state(ReportRow(fee, 3_300)))

        // The summary total and the row both read 3.300.
        rule.onAllNodesWithText("3.300", substring = true).assertCountEquals(2)
        rule.onAllNodesWithText("500.000", substring = true).assertCountEquals(0)
    }

    @Test
    fun `an income list draws income with a plus`() {
        val salary = testCategory("cat-1", name = "Salary", type = CategoryType.INCOME)
        val income = tx(TransactionType.INCOME, 10_000_000).copy(id = "i")
        show(
            state(ReportRow(income, 10_000_000)).copy(
                filter = ReportFilter.IncomeByCategory("cat-1"),
                categoriesById = mapOf(salary.id to salary),
            ),
        )

        rule.onNodeWithText("Salary").assertIsDisplayed()
        // The total and the row.
        rule.onAllNodesWithText("+10.000.000", substring = true).assertCountEquals(2)
    }

    @Test
    fun `an empty income list shows a neutral zero`() {
        var incomeColor = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                incomeColor = FinoteTheme.colors.income.color
                ReportListScreen(
                    state = state().copy(filter = ReportFilter.UncategorizedIncome),
                    onIntent = {},
                    onBack = {},
                )
            }
        }

        uncategorized().assertIsDisplayed()
        assertNotEquals(
            incomeColor,
            rule
                .textLayout("0\u00A0₫")
                .layoutInput.style.color,
        )
    }

    @Test
    fun `a category name stays in the title after a reload failure`() {
        val food = testCategory("cat-1", name = "Food")
        show(
            state(row("a", today)).copy(
                hasError = true,
                filter = ReportFilter.ByCategory("cat-1"),
                categoriesById = mapOf(food.id to food),
            ),
        )

        rule.onNodeWithText("Food").assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.transactions_uncategorized)).assertDoesNotExist()
    }

    @Test
    fun `a first load that failed shows no category title`() {
        show(state().copy(hasError = true, filter = ReportFilter.ByCategory("cat-1")))

        rule.onNodeWithText(context.getString(R.string.transactions_uncategorized)).assertDoesNotExist()
    }

    @Test
    fun `summary amount fits at font 2`() {
        val total = 1_234_567_890_123L
        show(state(row("a", today), total = total), fontScale = 2f)

        val amount = rule.onNode(hasText("1.234.567.890.123", substring = true))
        val results = mutableListOf<TextLayoutResult>()
        amount
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)

        assertTrue(amount.getUnclippedBoundsInRoot().width <= amount.onParent().getUnclippedBoundsInRoot().width)
        assertEquals(1, results.size)
        assertFalse("the amount should shrink, not overflow", results.single().didOverflowWidth)
    }
}
