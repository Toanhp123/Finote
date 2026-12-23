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
import io.github.toanhp123.finote.domain.category.model.DeleteImpact
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.categoryedit.component.ParentPickerSheet
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.CategoryDraft
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteChoice
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.DeleteSheet
import io.github.toanhp123.finote.ui.settings.categoryedit.logic.toDraft

private val red = 0xFFE53935.toInt()

private fun category(
    id: String,
    name: String,
    parentId: String? = null,
    isSystemDefault: Boolean = false,
    isHidden: Boolean = false,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = red,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = isSystemDefault,
    isHidden = isHidden,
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

// The parent field keeps its sheet state in the screen, so the sheet is drawn over the screen as the form would.
// A hidden parent shows its subtitle; it is the picked one, so it also shows the check.
@PreviewTest
@ScreenPreviews
@Composable
private fun CategoryEditParentPickerPreview() {
    val hidden = category("old", "Old subscriptions", isHidden = true)
    val parents = listOf(category("ride", "Transport"), category("shop", "Shopping"), hidden)
    Screen(create) {
        ParentPickerSheet(isVisible = true, parents = parents, selectedId = hidden.id, onPick = {}, onDismiss = {})
    }
}

// Everything the delete touches. A child target sits after its parent target, so its row names that parent.
@PreviewTest
@ScreenPreviews
@Composable
private fun CategoryEditDeleteMovePreview() =
    Screen(
        editing.copy(
            delete =
                DeleteSheet(
                    impact = DeleteImpact(transactions = 12, rules = 3, budgets = 1, plans = 2),
                    targets =
                        listOf(
                            category("ride", "Transport"),
                            category("dining", "Dining out"),
                            category("lunch", "Lunch", parentId = "dining"),
                        ),
                    choice = DeleteChoice.Into("ride"),
                ),
        ),
    )

@Composable
private fun Screen(
    state: CategoryEditState,
    overlay: @Composable () -> Unit = {},
) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            CategoryEditScreen(
                state = state,
                onIntent = {},
                onBack = {},
                onOpenChild = {},
                modifier = Modifier.statusBarsPadding(),
            )
            // Called last, as the form does, so its inline scrim covers the screen.
            overlay()
        }
    }
}
