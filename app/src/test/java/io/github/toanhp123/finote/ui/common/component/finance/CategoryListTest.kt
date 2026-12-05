package io.github.toanhp123.finote.ui.common.component.finance

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class CategoryListTest {
    @get:Rule
    val rule = createComposeRule()

    private val food = category("food", "Food", parentId = null)
    private val coffee = category("coffee", "Coffee", parentId = "food")

    private fun showList(isNoneShown: Boolean = true) {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.size(width = 300.dp, height = 600.dp).testTag("box")) {
                    CategoryList(
                        categories = listOf(food, coffee),
                        selectedId = null,
                        onPick = {},
                        isNoneShown = isNoneShown,
                    )
                }
            }
        }
    }

    @Test
    fun `a nested category row keeps the full-width click area`() {
        var indent = 0.dp
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                indent = FinoteTheme.spacing.xl
                Box(Modifier.size(width = 300.dp, height = 600.dp).testTag("box")) {
                    CategoryList(categories = listOf(food, coffee), selectedId = null, onPick = {})
                }
            }
        }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        // The merged node of a clickable row is the row itself, so its bounds are the click area.
        val child = rule.onNodeWithText("Coffee").getUnclippedBoundsInRoot()
        val parentTitle = rule.onNodeWithText("Food", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val childTitle = rule.onNodeWithText("Coffee", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(box.left, child.left)
        assertEquals(box.right, child.right)
        assertEquals(parentTitle.left + indent, childTitle.left)
    }

    @Test
    fun `the divider above a nested row starts at its title`() {
        showList(isNoneShown = false)

        val divider = rule.onNodeWithTag("finoteListDivider").getUnclippedBoundsInRoot()
        val childTitle = rule.onNodeWithText("Coffee", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(childTitle.left, divider.left)
    }

    @Test
    fun `the none row title starts where a category title starts`() {
        showList(isNoneShown = true)

        val none = ApplicationProvider.getApplicationContext<Context>().getString(R.string.cash_entry_no_category)
        val noneTitle = rule.onNodeWithText(none, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val foodTitle = rule.onNodeWithText("Food", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(foodTitle.left, noneTitle.left)
    }

    @Test
    fun `the none row takes part in the dividers`() {
        showList(isNoneShown = true)

        // none, food, coffee
        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(2)
    }

    @Test
    fun `without the none row two categories draw one divider`() {
        showList(isNoneShown = false)

        rule.onAllNodesWithTag("finoteListDivider").assertCountEquals(1)
    }

    private fun category(
        id: String,
        name: String,
        parentId: String?,
    ) = Category(
        id = id,
        name = name,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = CategoryType.EXPENSE,
        parentId = parentId,
        isSystemDefault = false,
        isHidden = false,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )
}
