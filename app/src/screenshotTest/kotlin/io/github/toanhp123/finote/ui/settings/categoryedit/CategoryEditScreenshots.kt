package io.github.toanhp123.finote.ui.settings.categoryedit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.CategoryDraft
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.toDraft

private val red = 0xFFE53935.toInt()

private fun category(
    id: String,
    name: String,
    parentId: String? = null,
    isSystemDefault: Boolean = false,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = red,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = isSystemDefault,
    isHidden = false,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)

private val food = category("food", "Food & drink")
private val all =
    listOf(
        food,
        category("bk", "Breakfast", parentId = "food"),
        category("coffee", "Coffee", parentId = "food"),
        category("ride", "Transport"),
    )

private val create =
    CategoryEditState(
        type = CategoryType.EXPENSE,
        draft = CategoryDraft(name = "", parentId = null, icon = "restaurant", color = red),
        categories = all,
        isCreate = true,
    )

private val editing =
    CategoryEditState(type = CategoryType.EXPENSE, draft = food.toDraft(), stored = food, categories = all)

@PreviewTest
@TallScreenPreviews
@Composable
private fun CategoryEditCreatePreview() = Screen(create)

@PreviewTest
@TallScreenPreviews
@Composable
private fun CategoryEditWithChildrenPreview() = Screen(editing)

@PreviewTest
@TallScreenPreviews
@Composable
private fun CategoryEditSystemLockedPreview() {
    val system = category("sys", "Bills", isSystemDefault = true)
    Screen(editing.copy(draft = system.toDraft(), stored = system, categories = all + system))
}

@PreviewTest
@ScreenPreviews
@Composable
private fun CategoryEditLoadErrorPreview() = Screen(CategoryEditState(type = CategoryType.EXPENSE, hasError = true))

@PreviewTest
@ScreenPreviews
@Composable
private fun CategoryEditLoadingPreview() = Screen(CategoryEditState(type = CategoryType.EXPENSE))

@Composable
private fun Screen(state: CategoryEditState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            CategoryEditScreen(
                state = state,
                onIntent = {},
                onBack = {},
                onOpenChild = {},
                modifier = Modifier.statusBarsPadding(),
            )
        }
    }
}
