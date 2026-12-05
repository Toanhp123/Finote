package io.github.toanhp123.finote.ui.settings.categoryedit.component

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
class SubcategorySectionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `category tiles and action icons put every title at the same x`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.width(300.dp)) {
                    SubcategorySection(
                        children = listOf(child("a", "Groceries"), child("b", "Eating out")),
                        onOpen = {},
                        onAdd = {},
                        onReorder = {},
                    )
                }
            }
        }

        val titles =
            listOf(
                "Groceries",
                context.getString(R.string.accounts_reorder),
                context.getString(R.string.category_edit_add_child),
            ).map { rule.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot().left }
        assertEquals(titles.toString(), 1, titles.toSet().size)
    }

    private fun child(
        id: String,
        name: String,
    ) = Category(
        id = id,
        name = name,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = CategoryType.EXPENSE,
        parentId = "p",
        isSystemDefault = false,
        isHidden = false,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )
}
