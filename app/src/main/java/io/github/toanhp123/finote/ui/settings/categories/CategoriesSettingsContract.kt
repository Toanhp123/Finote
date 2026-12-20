package io.github.toanhp123.finote.ui.settings.categories

import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.navigation.EditCategory
import io.github.toanhp123.finote.ui.settings.categories.logic.CategoryTree

/**
 * [type] is the selected tab and [tree] its categories. [expanded] holds the ids of the open top-level rows.
 * [reorder] is the draft order of the visible top-level rows while the reorder mode is on, and null otherwise.
 * [isLoading] is true until the first result; [hasError] is a first load that failed (a reload that fails with the
 * list on screen keeps it).
 */
data class CategoriesSettingsState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val type: CategoryType = CategoryType.EXPENSE,
    val tree: CategoryTree = CategoryTree(emptyList(), emptyList()),
    val expanded: Set<String> = emptySet(),
    val isHiddenExpanded: Boolean = false,
    val reorder: List<Category>? = null,
)

sealed interface CategoriesSettingsIntent {
    /** The user picked a tab; this ends the reorder mode. */
    data class TabSelected(
        val type: CategoryType,
    ) : CategoriesSettingsIntent

    data class ExpandToggled(
        val id: String,
    ) : CategoriesSettingsIntent

    data object HiddenSectionToggled : CategoriesSettingsIntent

    /** The eye button of [id]: hide it when shown, show it when hidden. */
    data class VisibilityToggled(
        val id: String,
    ) : CategoriesSettingsIntent

    data class CategoryClicked(
        val id: String,
    ) : CategoriesSettingsIntent

    data object AddClicked : CategoriesSettingsIntent

    data object ReorderClicked : CategoriesSettingsIntent

    /** The draft row at index [from] was dropped at index [to]. */
    data class ReorderMoved(
        val from: Int,
        val to: Int,
    ) : CategoriesSettingsIntent

    data object ReorderDone : CategoriesSettingsIntent

    data object ReorderCancelled : CategoriesSettingsIntent

    /** The user asked to load the list again after a storage error. */
    data object RetryClicked : CategoriesSettingsIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : CategoriesSettingsIntent
}

sealed interface CategoriesSettingsEffect {
    data class OpenEditCategory(
        val key: EditCategory,
    ) : CategoriesSettingsEffect

    /** A write failed; the route shows a snackbar. */
    data object ActionFailed : CategoriesSettingsEffect

    /** A reload failed while the list on screen kept its data: the route offers a Retry in a snackbar. */
    data object LoadFailed : CategoriesSettingsEffect
}
