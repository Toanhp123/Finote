package io.github.toanhp123.finote.ui.settings.categories

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.categories.logic.CategoryNode
import io.github.toanhp123.finote.ui.settings.categories.logic.CategoryTree

private fun category(
    id: String,
    name: String,
    icon: String,
    color: Int,
    parentId: String? = null,
    isHidden: Boolean = false,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = icon,
    color = color,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = false,
    isHidden = isHidden,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)

private val red = 0xFFE53935.toInt()
private val blue = 0xFF1E88E5.toInt()
private val green = 0xFF43A047.toInt()

private val food = category("food", "Food & drink", "restaurant", red)
private val transport = category("ride", "Transport", "directions_car", blue)
private val shopping = category("shop", "Shopping and household supplies", "shopping_bag", green)
private val home = category("home", "Home", "restaurant", blue, isHidden = true)

private val tree =
    CategoryTree(
        shown =
            listOf(
                CategoryNode(
                    food,
                    listOf(
                        category("bk", "Breakfast", "restaurant", red, parentId = "food"),
                        category("coffee", "Coffee", "restaurant", red, parentId = "food", isHidden = true),
                    ),
                ),
                CategoryNode(transport, emptyList()),
                CategoryNode(shopping, emptyList()),
            ),
        hidden = listOf(CategoryNode(home, emptyList())),
    )

private val listed = CategoriesSettingsState(isLoading = false, tree = tree, expanded = setOf("food"))

@PreviewTest
@ScreenPreviews
@Composable
private fun CategoriesListPreview() = Screen(listed)

@PreviewTest
@TallScreenPreviews
@Composable
private fun CategoriesHiddenExpandedPreview() = Screen(listed.copy(isHiddenExpanded = true))

@PreviewTest
@ScreenPreviews
@Composable
private fun CategoriesReorderPreview() = Screen(listed.copy(reorder = tree.shown.map { it.category }))

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoriesLoadingPreview() = Screen(CategoriesSettingsState())

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoriesErrorPreview() = Screen(CategoriesSettingsState(isLoading = false, hasError = true))

@Composable
private fun Screen(state: CategoriesSettingsState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            CategoriesSettingsScreen(
                state = state,
                onIntent = {},
                onBack = {},
                modifier = Modifier.statusBarsPadding(),
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}
