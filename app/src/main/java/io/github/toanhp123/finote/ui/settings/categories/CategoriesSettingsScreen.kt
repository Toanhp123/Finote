package io.github.toanhp123.finote.ui.settings.categories

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.CategoryReorderList
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.navigation.EditCategory
import io.github.toanhp123.finote.ui.settings.categories.component.CategoryChildRow
import io.github.toanhp123.finote.ui.settings.categories.component.CategoryParentRow
import io.github.toanhp123.finote.ui.settings.categories.component.HiddenSection
import io.github.toanhp123.finote.ui.settings.categories.logic.CategoryNode
import io.github.toanhp123.finote.ui.settings.categories.logic.CategoryTree
import kotlinx.coroutines.launch

@Composable
fun CategoriesSettingsRoute(
    viewModel: CategoriesSettingsViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenCategory: (EditCategory) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.category_snack_failed)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is CategoriesSettingsEffect.OpenEditCategory -> {
                onOpenCategory(effect.key)
            }

            CategoriesSettingsEffect.ActionFailed -> {
                scope.launch { snackbarState.show(failed) }
            }

            CategoriesSettingsEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) {
                        viewModel.onIntent(CategoriesSettingsIntent.RetryClicked)
                    }
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(CategoriesSettingsIntent.Resumed)
        onPauseOrDispose {}
    }
    // Back leaves the reorder mode first, without saving.
    BackHandler(enabled = state.reorder != null) { viewModel.onIntent(CategoriesSettingsIntent.ReorderCancelled) }
    CategoriesSettingsScreen(state, viewModel::onIntent, onClose, modifier, contentPadding)
}

@Composable
fun CategoriesSettingsScreen(
    state: CategoriesSettingsState,
    onIntent: (CategoriesSettingsIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val draft = state.reorder
    val spacing = FinoteTheme.spacing
    val isContent = !state.isLoading && !state.hasError && draft == null
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val scrollState = key(isContent) { rememberScrollState() }
    Column(modifier = modifier.fillMaxSize()) {
        CategoriesTopBar(
            isReorder = draft != null,
            canReorder = state.tree.shown.size > 1,
            onIntent = onIntent,
            onBack = onBack,
            isDividerShown = isContent && scrollState.canScrollBackward,
            pinned = { TypeTabs(state.type, onIntent, Modifier.padding(top = contentPadding.calculateTopPadding())) },
        )
        val body =
            if (draft == null) {
                // The tabs keep `sm` of the `xl` under them inside the top bar, above its divider.
                PaddingValues(top = spacing.xl - spacing.sm, bottom = contentPadding.calculateBottomPadding())
            } else {
                contentPadding
            }
        when {
            state.isLoading -> {
                FinoteSkeletonList(
                    PaddingValues(start = spacing.lg, top = body.calculateTopPadding(), end = spacing.lg),
                )
            }

            state.hasError -> {
                FinoteErrorState(onRetry = { onIntent(CategoriesSettingsIntent.RetryClicked) })
            }

            draft != null -> {
                CategoryReorderList(
                    rows = draft,
                    onMove = { from, to -> onIntent(CategoriesSettingsIntent.ReorderMoved(from, to)) },
                    modifier = Modifier.weight(1f).padding(horizontal = spacing.lg),
                    contentPadding = body,
                )
            }

            else -> {
                CategoryList(state, onIntent, body, scrollState, Modifier.weight(1f))
            }
        }
    }
}

// Pinned in the top bar above the skeleton, the error and the list, so the first row lands where the first loaded one
// does. The reorder mode has no tabs.
@Composable
private fun TypeTabs(
    selected: CategoryType,
    onIntent: (CategoriesSettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    val labels =
        mapOf(
            CategoryType.EXPENSE to stringResource(R.string.categories_tab_expense),
            CategoryType.INCOME to stringResource(R.string.categories_tab_income),
        )
    FinoteSegmented(
        options = CategoryType.entries,
        selected = selected,
        onSelect = { onIntent(CategoriesSettingsIntent.TabSelected(it)) },
        label = { labels.getValue(it) },
        modifier = modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, bottom = spacing.sm),
    )
}

@Composable
private fun CategoriesTopBar(
    isReorder: Boolean,
    canReorder: Boolean,
    onIntent: (CategoriesSettingsIntent) -> Unit,
    onBack: () -> Unit,
    isDividerShown: Boolean,
    pinned: @Composable () -> Unit,
) {
    if (isReorder) {
        FinoteTopBar(
            title = stringResource(R.string.categories_reorder),
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_close,
                    contentDescription = stringResource(R.string.categories_reorder_cancel),
                    onClick = { onIntent(CategoriesSettingsIntent.ReorderCancelled) },
                )
                FinoteIconButton(
                    iconRes = R.drawable.ic_check,
                    contentDescription = stringResource(R.string.categories_reorder_done),
                    onClick = { onIntent(CategoriesSettingsIntent.ReorderDone) },
                )
            },
        )
    } else {
        FinoteTopBar(
            title = stringResource(R.string.settings_categories_title),
            onBack = onBack,
            isDividerShown = isDividerShown,
            pinned = pinned,
            actions = {
                if (canReorder) {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_swap_vert,
                        contentDescription = stringResource(R.string.categories_reorder),
                        onClick = { onIntent(CategoriesSettingsIntent.ReorderClicked) },
                    )
                }
                FinoteIconButton(
                    iconRes = R.drawable.ic_add,
                    contentDescription = stringResource(R.string.categories_add),
                    onClick = { onIntent(CategoriesSettingsIntent.AddClicked) },
                )
            },
        )
    }
}

@Composable
private fun CategoryList(
    state: CategoriesSettingsState,
    onIntent: (CategoriesSettingsIntent) -> Unit,
    contentPadding: PaddingValues,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    // A child row and the divider above it start at the same indent.
    val childIndent = { row: CategoryRow -> if (row is CategoryRow.Child) spacing.lg else spacing.none }
    Column(
        modifier =
            modifier
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        if (state.tree.shown.isEmpty()) {
            FinoteEmptyState(
                iconRes = R.drawable.ic_category,
                title = stringResource(R.string.categories_empty_title),
                message = stringResource(R.string.categories_empty_message),
            )
        } else {
            FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = spacing.none) {
                FinoteRowList(state.tree.shown.categoryRows(state.expanded), indent = childIndent) { row ->
                    CategoryRowItem(row, state, onIntent, spacing.lg)
                }
            }
        }
        // Shown even when every category of the tab is hidden, or the user could never get one back.
        if (state.tree.hidden.isNotEmpty()) {
            HiddenSection(
                count = state.tree.hidden.size,
                isExpanded = state.isHiddenExpanded,
                onToggle = { onIntent(CategoriesSettingsIntent.HiddenSectionToggled) },
                rows = state.tree.hidden.categoryRows(state.expanded),
                indent = childIndent,
            ) { row -> CategoryRowItem(row, state, onIntent, spacing.lg) }
        }
    }
}

/** One row of a category list: a top-level category, or a child shown under its open parent. */
private sealed interface CategoryRow {
    data class Parent(
        val node: CategoryNode,
    ) : CategoryRow

    data class Child(
        val category: Category,
        val isParentHidden: Boolean,
    ) : CategoryRow
}

/** Flattens the tree so the dividers fall between every row, also between a parent and its children. */
private fun List<CategoryNode>.categoryRows(expanded: Set<String>): List<CategoryRow> =
    flatMap { node ->
        val children =
            if (node.category.id in expanded) {
                node.children.map { CategoryRow.Child(it, node.category.isHidden) }
            } else {
                emptyList()
            }
        listOf(CategoryRow.Parent(node)) + children
    }

@Composable
private fun CategoryRowItem(
    row: CategoryRow,
    state: CategoriesSettingsState,
    onIntent: (CategoriesSettingsIntent) -> Unit,
    childIndent: Dp,
) {
    when (row) {
        is CategoryRow.Parent -> {
            CategoryParentRow(
                category = row.node.category,
                childCount = row.node.children.size,
                isExpanded = row.node.category.id in state.expanded,
                onIntent = onIntent,
            )
        }

        is CategoryRow.Child -> {
            CategoryChildRow(row.category, row.isParentHidden, onIntent, childIndent)
        }
    }
}

@FinotePreviews
@Composable
private fun CategoriesSettingsScreenPreview() {
    val food = previewCategory("food", "Food & drink", parentId = null)
    val coffee = previewCategory("coffee", "Coffee", parentId = "food", isHidden = true)
    val home = previewCategory("home", "Home", parentId = null, isHidden = true)
    FinotePreviewSurface {
        CategoriesSettingsScreen(
            state =
                CategoriesSettingsState(
                    isLoading = false,
                    tree =
                        CategoryTree(
                            shown =
                                listOf(
                                    CategoryNode(food, listOf(previewCategory("bk", "Breakfast", "food"), coffee)),
                                    CategoryNode(previewCategory("tr", "Transport", null), emptyList()),
                                ),
                            hidden = listOf(CategoryNode(home, emptyList())),
                        ),
                    expanded = setOf("food"),
                ),
            onIntent = {},
            onBack = {},
        )
    }
}

private fun previewCategory(
    id: String,
    name: String,
    parentId: String?,
    isHidden: Boolean = false,
) = Category(
    id = id,
    name = name,
    nameKey = null,
    icon = "restaurant",
    color = PreviewRedArgb,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = false,
    isHidden = isHidden,
    sortOrder = 0,
    createdAt = 0L,
    updatedAt = 0L,
    deletedAt = null,
)
