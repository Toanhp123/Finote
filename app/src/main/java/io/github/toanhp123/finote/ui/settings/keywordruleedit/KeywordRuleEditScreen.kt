package io.github.toanhp123.finote.ui.settings.keywordruleedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.finance.categoryItems
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.BulkApplyDialog
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.keywordruleedit.component.DeleteRuleDialog
import io.github.toanhp123.finote.ui.settings.keywordruleedit.component.RuleCategoryPicker
import io.github.toanhp123.finote.ui.settings.keywordruleedit.logic.KeywordRuleDraft
import io.github.toanhp123.finote.ui.settings.keywordruleedit.logic.messageRes
import kotlinx.coroutines.launch

private const val NAME_MAX_LENGTH = 40
private const val SKELETON_FIELDS = 3

/** [onClose] runs when the screen should leave: after a save or a delete, when the rule is gone, or on Back. */
@Composable
fun KeywordRuleEditRoute(
    viewModel: KeywordRuleEditViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.category_snack_failed)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            KeywordRuleEditEffect.Close -> onClose()
            KeywordRuleEditEffect.ActionFailed -> scope.launch { snackbarState.show(failed) }
        }
    }
    KeywordRuleEditScreen(state, viewModel::onIntent, onClose, modifier)
}

@Composable
fun KeywordRuleEditScreen(
    state: KeywordRuleEditState,
    onIntent: (KeywordRuleEditIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft
    val listState = rememberLazyListState()
    // The overlays are drawn after the body in the same Box, so an inline overlay (preview mode) covers the top bar.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            FinoteTopBar(
                title =
                    stringResource(
                        if (state.isCreate) {
                            R.string.keyword_rule_edit_title_new
                        } else {
                            R.string.keyword_rule_edit_title_edit
                        },
                    ),
                onBack = onBack,
                isDividerShown = draft != null && listState.canScrollBackward,
                actions = {
                    if (state.stored != null) {
                        FinoteIconButton(
                            iconRes = R.drawable.ic_delete,
                            contentDescription = stringResource(R.string.keyword_rule_edit_delete),
                            onClick = { onIntent(KeywordRuleEditIntent.DeleteClicked) },
                        )
                    }
                },
            )
            if (draft == null) {
                // Loading: one block per field (the two fields and the category choice), `sm` under the top bar.
                FieldSkeletons(
                    count = SKELETON_FIELDS,
                    modifier =
                        Modifier.padding(
                            start = FinoteTheme.spacing.lg,
                            top = FinoteTheme.spacing.sm,
                            end = FinoteTheme.spacing.lg,
                        ),
                )
            } else {
                RuleForm(state, draft, onIntent, listState = listState, modifier = Modifier.weight(1f))
                // Pinned under the scrolled form, above the keyboard (the Column's imePadding).
                FinoteButton(
                    text = stringResource(R.string.cash_entry_save),
                    onClick = { onIntent(KeywordRuleEditIntent.SaveClicked) },
                    modifier = Modifier.fillMaxWidth().padding(FinoteTheme.spacing.lg),
                    enabled = state.isSaveEnabled,
                    isLoading = state.isSaving,
                )
            }
        }
        DeleteRuleDialog(
            isVisible = state.isDeleteOpen,
            keyword = state.stored?.keyword.orEmpty(),
            onConfirm = { onIntent(KeywordRuleEditIntent.DeleteConfirmed) },
            onDismiss = { onIntent(KeywordRuleEditIntent.DeleteDismissed) },
        )
        BulkApplyDialog(
            count = state.bulkApplyCount,
            onConfirm = { onIntent(KeywordRuleEditIntent.BulkApplyConfirmed) },
            onDismiss = { onIntent(KeywordRuleEditIntent.BulkApplyDismissed) },
        )
    }
}

/** The fields, the category tabs and the categories as one list, so a tall form or a big font scrolls. */
@Composable
private fun RuleForm(
    state: KeywordRuleEditState,
    draft: KeywordRuleDraft,
    onIntent: (KeywordRuleEditIntent) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    // The tab starts on the type of the selected category.
    var type by rememberSaveable {
        mutableStateOf(state.categories.firstOrNull { it.id == draft.categoryId }?.type ?: CategoryType.EXPENSE)
    }
    // `sm` under the top bar, as `FinoteForm` draws it.
    LazyColumn(modifier = modifier, state = listState, contentPadding = PaddingValues(top = spacing.sm)) {
        item(key = "fields") { Fields(state, draft, onIntent) }
        item(key = "category_picker") {
            RuleCategoryPicker(
                type = type,
                onTypeChange = { type = it },
                modifier =
                    Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.xl, bottom = spacing.sm),
            )
        }
        // A rule needs a category, so there is no "none" row. The rows reach the edge: only their content is indented,
        // at both ends, so the check and the dividers end at the side margin.
        val breakout = spacing.lg - spacing.md
        categoryItems(
            categories = state.categories.filter { it.type == type },
            selectedId = draft.categoryId,
            onPick = { id -> id?.let { onIntent(KeywordRuleEditIntent.DraftChanged(draft.copy(categoryId = it))) } },
            isNoneShown = false,
            insets = PaddingValues(start = breakout, end = breakout),
            step = spacing.xl,
        )
    }
}

@Composable
private fun Fields(
    state: KeywordRuleEditState,
    draft: KeywordRuleDraft,
    onIntent: (KeywordRuleEditIntent) -> Unit,
) {
    Column(
        modifier = Modifier.padding(start = FinoteTheme.spacing.lg, end = FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg),
    ) {
        FinoteTextField(
            value = draft.keyword,
            onValueChange = { onIntent(KeywordRuleEditIntent.DraftChanged(draft.copy(keyword = it))) },
            label = stringResource(R.string.cash_entry_rule_keyword),
            modifier = Modifier.fillMaxWidth(),
            errorText = state.error?.let { stringResource(it.messageRes()) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        FinoteTextField(
            value = draft.merchantName,
            onValueChange = { onIntent(KeywordRuleEditIntent.DraftChanged(draft.copy(merchantName = it))) },
            label = stringResource(R.string.cash_entry_rule_name),
            modifier = Modifier.fillMaxWidth(),
            maxLength = NAME_MAX_LENGTH,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
    }
}
