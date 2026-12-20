package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.attentionCategory
import io.github.toanhp123.finote.ui.overview.attentionStatus
import io.github.toanhp123.finote.ui.overview.logic.attentionRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class AttentionBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta")
    private val categories = names.mapIndexed { i, name -> attentionCategory("c$i", name) }.associateBy { it.id }
    private val clicked = mutableListOf<String>()
    private var uncategorizedClicks = 0
    private var budgetLinkClicks = 0

    private fun statuses(count: Int): List<BudgetStatus> = List(count) { attentionStatus("c$it") }

    private fun show(
        attention: List<BudgetStatus>,
        uncategorizedCount: Int = 0,
    ) = rule.setContent {
        FinoteTheme {
            AttentionBlock(
                rows = attentionRows(attention, uncategorizedCount, categories),
                onCategoryClick = { clicked += it },
                onUncategorizedClick = { uncategorizedClicks++ },
                onBudgetLink = { budgetLinkClicks++ },
            )
        }
    }

    private fun uncategorized(count: Int) =
        context.resources.getQuantityString(R.plurals.overview_uncategorized, count, count)

    @Test
    fun `shows at most 3 rows`() {
        show(statuses(4))

        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onAllNodesWithText(names[3]).assertCountEquals(0)
    }

    @Test
    fun `categories come before the uncategorized row`() {
        show(statuses(2), uncategorizedCount = 5)

        val last = rule.onNodeWithText(names[1]).getUnclippedBoundsInRoot()
        val row = rule.onNodeWithText(uncategorized(5)).getUnclippedBoundsInRoot()
        assertTrue("the uncategorized row is under the categories", row.top >= last.bottom)
    }

    @Test
    fun `no uncategorized row when three categories fill the block`() {
        show(statuses(3), uncategorizedCount = 5)

        rule.onAllNodesWithText(uncategorized(5)).assertCountEquals(0)
        names.take(3).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `uncategorized alone shows its row with the count`() {
        show(emptyList(), uncategorizedCount = 7)

        rule.onNodeWithText(text(R.string.overview_attention)).assertIsDisplayed()
        rule.onNodeWithText(uncategorized(7)).assertIsDisplayed()
    }

    @Test
    fun `a category row opens its category`() {
        show(statuses(2))

        rule.onNodeWithText(names[1]).performClick()

        assertEquals(listOf("c1"), clicked)
    }

    @Test
    fun `the uncategorized row opens the uncategorized list`() {
        show(statuses(1), uncategorizedCount = 2)

        rule.onNodeWithText(uncategorized(2)).performClick()

        assertEquals(1, uncategorizedClicks)
        assertTrue(clicked.isEmpty())
    }

    @Test
    fun `hidden when empty, header included`() {
        show(emptyList(), uncategorizedCount = 0)

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
        rule.onAllNodesWithText(text(R.string.tab_budget)).assertCountEquals(0)
    }

    @Test
    fun `the header action opens the budget tab`() {
        show(statuses(1))

        rule.onNodeWithText(text(R.string.tab_budget)).performClick()

        assertEquals(1, budgetLinkClicks)
    }

    @Test
    fun `a budget whose category is unknown draws no row`() {
        show(listOf(attentionStatus("gone")))

        rule.onAllNodesWithText(text(R.string.overview_attention)).assertCountEquals(0)
    }

    private fun text(id: Int) = context.getString(id)
}
