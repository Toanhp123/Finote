package io.github.toanhp123.finote.ui.settings.categoryedit

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.model.DeleteImpact
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteChoice
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteSheet
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.toDraft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class CategoryEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private val intents = mutableListOf<CategoryEditIntent>()

    private fun show(state: CategoryEditState) {
        rule.setContent {
            FinoteTheme {
                CategoryEditScreen(state = state, onIntent = { intents += it }, onBack = {}, onOpenChild = {})
            }
        }
    }

    @Test
    fun `a load error shows the error state with the top bar, and no form or Save`() {
        show(CategoryEditState(type = CategoryType.EXPENSE, hasError = true))

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.category_edit_title_edit)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.category_edit_name)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
    }

    @Test
    fun `a load error in create mode keeps the new category title`() {
        show(CategoryEditState(type = CategoryType.EXPENSE, isCreate = true, hasError = true))

        rule.onNodeWithText(text(R.string.category_edit_title_new)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.category_edit_title_edit)).assertDoesNotExist()
    }

    @Test
    fun `loading shows field skeleton blocks and no footer`() {
        show(CategoryEditState(type = CategoryType.EXPENSE))

        rule.onNodeWithText(text(R.string.category_edit_title_edit)).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(FIELD_BLOCKS)
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
    }

    @Test
    fun `Retry in the error state sends RetryClicked`() {
        show(CategoryEditState(type = CategoryType.EXPENSE, hasError = true))

        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<CategoryEditIntent>(CategoryEditIntent.RetryClicked), intents)
    }

    @Test
    fun `reorder mode hides the form footer`() {
        val parent = testCategory(id = "p", name = "Parent")
        val children =
            listOf(
                testCategory(id = "a", name = "Alpha", parentId = "p"),
                testCategory(id = "b", name = "Beta", parentId = "p"),
            )
        show(
            CategoryEditState(
                type = parent.type,
                draft = parent.toDraft(),
                stored = parent,
                categories =
                    listOf(parent) + children,
            ),
        )
        rule.onNodeWithText(text(R.string.cash_entry_save)).assertIsDisplayed()

        rule.onNodeWithText(text(R.string.accounts_reorder)).performScrollTo().performClick()

        rule.onNodeWithText(text(R.string.cash_entry_save)).assertDoesNotExist()
        // Reorder mode keeps its own Done button.
        rule.onNodeWithText(text(R.string.accounts_reorder_done)).assertIsDisplayed()
    }

    @Test
    fun `the delete sheet counts the recurring plans`() {
        val stored = testCategory(id = "c", name = "Bills")
        show(
            CategoryEditState(
                type = stored.type,
                draft = stored.toDraft(),
                stored = stored,
                categories = listOf(stored),
                delete =
                    DeleteSheet(
                        impact = DeleteImpact(transactions = 0, rules = 0, budgets = 0, plans = 2),
                        targets = emptyList(),
                        choice = DeleteChoice.Unset,
                    ),
            ),
        )

        val notice = context.resources.getQuantityString(R.plurals.category_delete_plans_text, 2, 2)
        rule.onNodeWithText(notice).assertIsDisplayed()
    }

    private companion object {
        const val FIELD_BLOCKS = 4
    }
}
