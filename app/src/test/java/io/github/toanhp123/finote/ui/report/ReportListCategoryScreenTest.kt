package io.github.toanhp123.finote.ui.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.report.logic.byDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/** The blocks above a category's rows. Vietnamese, as in [ReportListScreenTest]; tall, so every item is composed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h2000dp")
class ReportListCategoryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val locale get() = context.resources.configuration.locales[0]
    private val today = LocalDate.of(2026, 12, 7)
    private val december = YearMonth.from(today)
    private val november = december.minusMonths(1)
    private val food = testCategory("food", name = "Food")
    private val coffee = testCategory("coffee", name = "Coffee", parentId = "food")

    private lateinit var view: View
    private var shown by mutableStateOf<ReportListState?>(null)
    private val intents = mutableListOf<ReportListIntent>()

    private val budget =
        BudgetStatus(
            budget = testBudget("b", december, "food", 3_500_000),
            spent = 3_200_000,
            carry = 0,
            available = 3_500_000,
            state = BudgetState.WARNING,
            percent = 91,
        )

    private val blocks =
        CategoryBlocks(
            months = listOf(MonthAmount(november, 400_000, true), MonthAmount(december, 600_000, true)),
            parts = listOf(CategoryPart("food", 450_000), CategoryPart("coffee", 150_000)),
            budget = budget,
        )

    private val noon = today.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val row = ReportRow(tx(TransactionType.EXPENSE, 600_000, at = noon).copy(id = "a"), 600_000)

    private fun state(
        category: CategoryBlocks? = blocks,
        rows: List<ReportRow> = listOf(row),
        total: Long = 600_000,
    ) = ReportListState(
        isLoading = false,
        month = december,
        filter = ReportFilter.ByCategory("food"),
        today = today,
        rows = rows,
        days = rows.byDay(ZoneOffset.UTC),
        total = total,
        categoriesById = listOf(food, coffee).associateBy { it.id },
        category = category,
    )

    private fun show(state: ReportListState) {
        shown = state
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
                ReportListScreen(state = checkNotNull(shown), onIntent = { intents += it }, onBack = {})
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun money(
        amount: Long,
        kind: MoneyKind,
    ) = formatMoney(amount, kind, locale)

    private fun reading(
        month: YearMonth,
        figure: String,
    ) = context.getString(R.string.months_reading, formatMonthYear(month, locale), figure)

    // The small print's figures are heard as "Spent X / Y".
    private val budgetFigures
        get() =
            "${text(R.string.budget_spent)} ${money(3_200_000, MoneyKind.Neutral)} / " +
                money(3_500_000, MoneyKind.Neutral)

    private fun top(value: String): Dp = rule.onNodeWithText(value).getUnclippedBoundsInRoot().top

    @Test
    fun `the blocks come above the days in order`() {
        show(state())

        val tops =
            listOf(
                top(formatMonthYear(december, locale)),
                top(text(R.string.tab_budget)),
                top(budgetFigures),
                top(text(R.string.category_months)),
                top(text(R.string.category_parts)),
                top(text(R.string.transactions_today)),
            )

        assertEquals(tops.sortedBy { it.value }, tops)
    }

    @Test
    fun `the budget shows its bar and small print, with a marker only in the current month`() {
        // Without rows nothing but the marker can follow the day of today.
        val page = state(category = blocks.copy(months = emptyList(), parts = emptyList()), rows = emptyList())

        fun drawnAt(day: LocalDate): Bitmap {
            shown = page.copy(today = day)
            rule.waitForIdle()
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            return bitmap
        }
        show(page)

        rule.onNodeWithText(budgetFigures).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.budget_word_near)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertIsDisplayed()
        assertFalse(drawnAt(december.atDay(5)).sameAs(drawnAt(december.atDay(25))))
        val january = december.plusMonths(1)
        assertTrue(drawnAt(january.atDay(5)).sameAs(drawnAt(january.atDay(25))))
        // No tick, so nothing explains one.
        rule.onNodeWithText(text(R.string.tab_budget)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertDoesNotExist()
    }

    @Test
    fun `no budget block without a budget and no parts block without parts`() {
        show(state(category = blocks.copy(parts = emptyList(), budget = null)))

        rule.onNodeWithText(budgetFigures).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.tab_budget)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.category_parts)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.category_months)).assertIsDisplayed()

        // With no block at all the days start where they do on a page that never has blocks: no empty item.
        shown = state(category = null)
        val plain = top(text(R.string.transactions_today))
        shown = state(category = CategoryBlocks(emptyList(), emptyList(), null))

        rule.onNodeWithText(text(R.string.category_months)).assertDoesNotExist()
        assertEquals(plain, top(text(R.string.transactions_today)))
    }

    @Test
    fun `the parent's own part has its own title`() {
        show(state())

        rule.onNodeWithText(text(R.string.category_part_own)).assertIsDisplayed()
        rule.onNodeWithText("Coffee").assertIsDisplayed()
        rule.onNodeWithText(money(450_000, MoneyKind.Expense)).assertIsDisplayed()
        rule.onNodeWithText(money(150_000, MoneyKind.Expense)).assertIsDisplayed()
        // The top bar alone: the part is not titled by the parent's name.
        rule.onAllNodesWithText("Food").assertCountEquals(1)
    }

    @Test
    fun `a part of a category not loaded yet reads as uncategorized`() {
        show(state(category = blocks.copy(parts = listOf(CategoryPart("gone", 150_000))), rows = emptyList()))

        rule.onNodeWithText(text(R.string.transactions_uncategorized)).assertIsDisplayed()
        rule.onNodeWithText("gone").assertDoesNotExist()
    }

    @Test
    fun `a part row is not clickable`() {
        show(state())

        val part = rule.onNodeWithText("Coffee")
        part.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        // TalkBack reads the name with its amount.
        part.assert(hasText(money(150_000, MoneyKind.Expense)))
    }

    @Test
    fun `a category without rows shows its blocks and the empty text`() {
        show(state(rows = emptyList(), total = 0))

        rule.onNodeWithText(budgetFigures).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.category_months)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.category_parts)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.report_list_empty)).assertIsDisplayed()
        assertTrue(top(text(R.string.category_parts)) < top(text(R.string.report_list_empty)))
    }

    @Test
    fun `a net refund page reads the same in its total and its months`() {
        val refunded = money(50_000, MoneyKind.Income)
        val months = listOf(MonthAmount(november, 10_000, true), MonthAmount(december, -50_000, true))
        show(state(category = CategoryBlocks(months, emptyList(), null), rows = emptyList(), total = -50_000))

        rule.onNodeWithText(refunded).assertIsDisplayed()
        rule.onNodeWithText(reading(december, refunded)).assertIsDisplayed()
    }

    @Test
    fun `picking a column sends its month`() {
        show(state())

        rule.onNodeWithContentDescription(reading(november, money(400_000, MoneyKind.Expense))).performClick()

        assertEquals(listOf<ReportListIntent>(ReportListIntent.ColumnSelected(november)), intents)

        shown = state().copy(selectedMonth = november)
        rule.onNodeWithText(reading(november, money(400_000, MoneyKind.Expense))).assertIsDisplayed()
        // The page stays on its own month.
        rule.onNodeWithText(formatMonthYear(december, locale)).assertIsDisplayed()
    }
}
