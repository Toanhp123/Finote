package io.github.toanhp123.finote.ui.budget

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import io.github.toanhp123.finote.domain.budget.model.BudgetState as Level

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class BudgetScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val november = YearMonth.of(2026, 11)
    private val start = BudgetState(month = november, currentMonth = november, today = LocalDate.of(2026, 11, 15))
    private val populated =
        start.copy(total = status("t", null), rows = listOf(row("food", "Food")), isLoading = false)

    private fun show(
        state: BudgetState,
        onIntent: (BudgetIntent) -> Unit = {},
    ) = rule.setContent { FinoteTheme { BudgetScreen(state = state, onIntent = onIntent) } }

    private fun text(id: Int) = context.getString(id)

    private fun editOf(name: String) = context.getString(R.string.budget_edit_cd, name)

    @Test
    fun `no total budget still shows the month switcher`() {
        show(populated.copy(total = null))

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
        rule.onAllNodesWithText(text(R.string.budget_left_label)).assertCountEquals(0)
    }

    @Test
    fun `next month is off when the clock is before the shown month`() {
        show(populated.copy(currentMonth = november.minusMonths(1)))

        rule.onNodeWithContentDescription(text(R.string.overview_month_next_cd)).assertIsNotEnabled()
    }

    @Test
    fun `first load shows the month switcher and no card`() {
        show(start)

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertIsDisplayed()
        rule.onAllNodesWithText(text(R.string.budget_left_label)).assertCountEquals(0)
    }

    @Test
    fun `first load shows the skeleton`() {
        show(start)

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(SKELETON_ROWS)
        rule.onAllNodesWithText(text(R.string.budget_empty)).assertCountEquals(0)
    }

    @Test
    fun `month change from an empty month keeps the empty layout, not a skeleton`() {
        var state by mutableStateOf(start.copy(isLoading = false))
        rule.setContent { FinoteTheme { BudgetScreen(state = state, onIntent = {}) } }
        rule.onNodeWithText(text(R.string.budget_empty)).assertIsDisplayed()

        state = state.copy(month = november.minusMonths(1), isLoading = true)
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.budget_empty)).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(0)
    }

    @Test
    fun `retry after an error shows the skeleton again`() {
        var state by mutableStateOf(start.copy(isLoading = false, hasError = true))
        rule.setContent { FinoteTheme { BudgetScreen(state = state, onIntent = {}) } }
        rule.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed()

        state = state.copy(isLoading = true, hasError = false)
        rule.waitForIdle()

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(SKELETON_ROWS)
        rule.onAllNodesWithText(text(R.string.budget_empty)).assertCountEquals(0)
    }

    @Test
    fun `a load error shows the shared error text and Retry sends the intent`() {
        val intents = mutableListOf<BudgetIntent>()
        show(start.copy(isLoading = false, hasError = true), onIntent = { intents += it })

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf(BudgetIntent.RetryClicked), intents)
    }

    @Test
    fun `month change keeps the total card`() {
        show(populated.copy(isLoading = true))

        // A skeleton has no label: the label and the row name are the cards (D5).
        rule.onNodeWithText(text(R.string.budget_left_label)).assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(0)
    }

    @Test
    fun `tapping the total card or a row opens the report list`() {
        val intents = mutableListOf<BudgetIntent>()
        show(populated, onIntent = { intents += it })

        rule.onNode(hasClickAction() and hasText(text(R.string.budget_left_label))).performClick()
        rule.onNode(hasClickAction() and hasText("Food")).performClick()

        assertEquals(listOf(BudgetIntent.TotalClicked, BudgetIntent.RowClicked("food")), intents)
    }

    @Test
    fun `the current month edits and deletes a row from its menu`() {
        val intents = mutableListOf<BudgetIntent>()
        show(populated, onIntent = { intents += it })
        rule.onAllNodesWithContentDescription(editOf(text(R.string.budget_total_title))).assertCountEquals(1)

        rule.onNodeWithText("Food").performTouchInput { longClick() }
        rule.onNodeWithText(text(R.string.action_edit)).performClick()
        rule.onNodeWithText("Food").performTouchInput { longClick() }
        rule.onNodeWithText(text(R.string.action_delete)).performClick()

        assertEquals(listOf(BudgetIntent.EditClicked("b-food"), BudgetIntent.DeleteClicked("b-food")), intents)
    }

    @Test
    fun `a past month cannot edit or delete`() {
        show(populated.copy(month = november.minusMonths(1)))

        assertReadOnly()
    }

    @Test
    fun `old cards of a loading month cannot be edited or deleted`() {
        // The month is already the current one, but the figures on screen are still the old month's.
        show(populated.copy(isLoading = true))

        assertReadOnly()
    }

    private fun assertReadOnly() {
        rule.onAllNodesWithContentDescription(editOf(text(R.string.budget_total_title))).assertCountEquals(0)
        val row = rule.onNodeWithText("Food")
        row.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
        row.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    @Test
    fun `total without rows has no section label but keeps the marker hint`() {
        show(populated.copy(rows = emptyList()))

        rule.onAllNodesWithText(text(R.string.budget_section_categories)).assertCountEquals(0)
        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertIsDisplayed()
    }

    @Test
    fun `past month total without rows has no section label and no hint`() {
        show(populated.copy(rows = emptyList(), month = november.minusMonths(1)))

        rule.onAllNodesWithText(text(R.string.budget_section_categories)).assertCountEquals(0)
        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertDoesNotExist()
    }

    @Test
    fun `rows come with the section label`() {
        show(populated)

        rule.onNodeWithText(text(R.string.budget_section_categories)).assertIsDisplayed()
    }

    @Test
    fun `marker hint only in the current month`() {
        show(populated)

        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertIsDisplayed()
    }

    @Test
    fun `no marker hint in a past month`() {
        show(populated.copy(month = november.minusMonths(1)))

        rule.onNodeWithText(text(R.string.budget_marker_hint)).assertDoesNotExist()
    }

    private fun status(
        id: String,
        categoryId: String?,
    ) = BudgetStatus(
        budget = Budget(id, categoryId, 1_000_000, november, false, 80, null, 0, 0),
        spent = 400_000,
        carry = 0,
        available = 1_000_000,
        state = Level.NORMAL,
        percent = 40,
    )

    private fun row(
        id: String,
        name: String,
    ) = BudgetRowUi(
        status = status("b-$id", id),
        category =
            Category(
                id = id,
                name = name,
                nameKey = null,
                icon = "restaurant",
                color = 0xFFE53935.toInt(),
                type = CategoryType.EXPENSE,
                parentId = null,
                isSystemDefault = false,
                isHidden = false,
                sortOrder = 0,
                createdAt = 0,
                updatedAt = 0,
                deletedAt = null,
            ),
    )
}

private const val SKELETON_ROWS = 3
