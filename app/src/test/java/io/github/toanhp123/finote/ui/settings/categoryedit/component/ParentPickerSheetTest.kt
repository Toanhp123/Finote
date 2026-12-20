package io.github.toanhp123.finote.ui.settings.categoryedit.component

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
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
class ParentPickerSheetTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `rows in a padded sheet reach the sheet edge`() {
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    ParentPickerSheet(
                        isVisible = true,
                        parents = listOf(parent("food", "Food")),
                        selectedId = null,
                        onPick = {},
                        onDismiss = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        // The sheet surface is as wide as the window; its side padding must not narrow the rows.
        val sheet = rule.onRoot().getUnclippedBoundsInRoot()
        val row = rule.onNodeWithText("Food").getUnclippedBoundsInRoot()
        assertEquals(sheet.left, row.left)
        assertEquals(sheet.right, row.right)
    }

    @Test
    fun `hidden parent shows its subtitle and the selected check`() {
        val hiddenLabel = ApplicationProvider.getApplicationContext<Context>().getString(R.string.category_hidden_label)
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    ParentPickerSheet(
                        isVisible = true,
                        parents = listOf(parent("food", "Food"), parent("trip", "Trip", isHidden = true)),
                        selectedId = "trip",
                        onPick = {},
                        onDismiss = {},
                    )
                }
            }
        }
        rule.waitForIdle()

        // The hidden label is the row's subtitle, and only the picked row has `selected` semantics (the check).
        rule.onNodeWithText(hiddenLabel).assertIsDisplayed()
        rule.onNodeWithText("Trip").assertIsSelected()
        rule.onNodeWithText("Food").assertIsNotSelected()
    }

    private fun parent(
        id: String,
        name: String,
        isHidden: Boolean = false,
    ) = Category(
        id = id,
        name = name,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = CategoryType.EXPENSE,
        parentId = null,
        isSystemDefault = false,
        isHidden = isHidden,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )
}
