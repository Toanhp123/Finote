package io.github.toanhp123.finote.ui.settings.categoryedit.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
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
class ParentPickerSheetTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `rows in a padded sheet reach the sheet edge`() {
        rule.setContent {
            // Inline mode draws the sheet in one window, so the root is the sheet's width.
            CompositionLocalProvider(LocalInspectionMode provides true) {
                FinoteTheme(dynamicColor = false) {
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

    private fun parent(
        id: String,
        name: String,
    ) = Category(
        id = id,
        name = name,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = CategoryType.EXPENSE,
        parentId = null,
        isSystemDefault = false,
        isHidden = false,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )
}
