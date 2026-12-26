package io.github.toanhp123.finote.ui.settings.recurringedit

import android.Manifest
import android.content.res.Resources
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.layout.FinoteForm
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDatePicker
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurring.component.PeriodAnswerSheet
import io.github.toanhp123.finote.ui.settings.recurring.logic.textRes
import io.github.toanhp123.finote.ui.settings.recurringedit.component.DeletePlanDialog
import io.github.toanhp123.finote.ui.settings.recurringedit.component.PeriodHistory
import io.github.toanhp123.finote.ui.settings.recurringedit.component.PickSheet
import io.github.toanhp123.finote.ui.settings.recurringedit.component.RecurringForm
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditMessage
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.accountOptions
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.categoryOptions
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.textRes
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.withAccount
import kotlinx.coroutines.launch

private const val SKELETON_FIELDS = 4

// These show on their own field, not above Save.
private val FIELD_ERRORS = setOf(RecurringEditError.NAME, RecurringEditError.AMOUNT, RecurringEditError.INTERVAL)

/**
 * [onClose] runs when the screen should leave. A non-null message is for the host to show, as it must outlive this
 * screen.
 */
@Composable
fun RecurringEditRoute(
    viewModel: RecurringEditViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: (message: String?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.onIntent(RecurringEditIntent.PermissionAnswered)
        }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            RecurringEditEffect.AskNotificationPermission -> {
                // Below Android 13 there is no runtime permission to ask for.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.onIntent(RecurringEditIntent.PermissionAnswered)
                }
            }

            is RecurringEditEffect.Close -> {
                onClose(effect.message?.let { resources.text(it) })
            }

            is RecurringEditEffect.Answered -> {
                scope.launch { snackbarState.show(resources.getString(effect.message.textRes())) }
            }
        }
    }
    RecurringEditScreen(state, viewModel::onIntent, onBack = { onClose(null) }, modifier, contentPadding)
}

/** [contentPadding] is `padding.page`: [FinoteForm] pads itself with it, so the Save footer sits on the keyboard. */
@Composable
fun RecurringEditScreen(
    state: RecurringEditState,
    onIntent: (RecurringEditIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val draft = state.draft
    val isContent = !state.hasError && draft != null
    // A new state per content body, so the form does not return at an old scroll.
    val formScroll = key(isContent) { rememberScrollState() }
    // Leaving would lose the outcome of a running write.
    BackHandler(enabled = state.isBusy) {}
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        // The overlays are drawn after the body in the same Box, so an inline overlay (preview mode) covers the
        // top bar.
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                val title =
                    if (state.id == null) R.string.recurring_edit_title_new else R.string.recurring_edit_title
                FinoteTopBar(
                    title = stringResource(title),
                    onBack = { if (!state.isBusy) onBack() },
                    isDividerShown = isContent && formScroll.canScrollBackward,
                )
                if (state.hasError) {
                    FinoteErrorState(onRetry = { onIntent(RecurringEditIntent.RetryClicked) })
                } else if (draft == null) {
                    // Loading: one block per field, no footer.
                    FinoteForm(contentPadding = contentPadding) { FieldSkeletons(SKELETON_FIELDS) }
                } else {
                    PlanForm(state, draft, onIntent, contentPadding, formScroll)
                }
            }
            RecurringEditOverlays(state, onIntent)
        }
    }
}

@Composable
private fun PlanForm(
    state: RecurringEditState,
    draft: RecurringEditDraft,
    onIntent: (RecurringEditIntent) -> Unit,
    contentPadding: PaddingValues,
    scrollState: ScrollState,
) {
    FinoteForm(
        contentPadding = contentPadding,
        scrollState = scrollState,
        footer = { SaveFooter(state, draft, onIntent) },
    ) {
        RecurringForm(
            draft = draft,
            accounts = state.accounts,
            categories = state.categories,
            error = state.error,
            onDraftChange = { onIntent(RecurringEditIntent.DraftChanged(it)) },
            onPick = { onIntent(RecurringEditIntent.PickerOpened(it)) },
        )
        PlanSections(state, onIntent)
    }
}

/** What a stored plan adds to the form, each a group of its own: its periods, pause or resume, and delete last. */
@Composable
private fun ColumnScope.PlanSections(
    state: RecurringEditState,
    onIntent: (RecurringEditIntent) -> Unit,
) {
    val detail = state.detail ?: return
    PeriodHistory(
        detail = detail,
        isBusy = state.isBusy,
        onOpen = { onIntent(RecurringEditIntent.PeriodClicked(it)) },
        onReopen = { onIntent(RecurringEditIntent.ReopenClicked(it)) },
    )
    FinoteButton(
        text =
            stringResource(
                if (detail.plan.isActive) R.string.recurring_edit_pause else R.string.recurring_edit_resume,
            ),
        onClick = { onIntent(RecurringEditIntent.ActiveToggled) },
        modifier = Modifier.fillMaxWidth(),
        style = FinoteButtonStyle.Secondary,
        enabled = !state.isBusy,
    )
    FinoteButton(
        text = stringResource(R.string.recurring_edit_delete),
        onClick = { onIntent(RecurringEditIntent.DeleteClicked) },
        modifier = Modifier.fillMaxWidth(),
        style = FinoteButtonStyle.Danger,
        enabled = !state.isBusy,
    )
}

@Composable
private fun SaveFooter(
    state: RecurringEditState,
    draft: RecurringEditDraft,
    onIntent: (RecurringEditIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        state.error?.takeUnless { it in FIELD_ERRORS }?.let {
            Text(
                text = stringResource(it.textRes()),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = FinoteTheme.colors.expense.color,
                style = FinoteTheme.typography.caption,
            )
        }
        FinoteButton(
            text = stringResource(R.string.cash_entry_save),
            onClick = { onIntent(RecurringEditIntent.SaveClicked) },
            modifier = Modifier.fillMaxWidth(),
            enabled = draft.isSaveable,
            isLoading = state.isBusy,
        )
    }
}

@Composable
private fun RecurringEditOverlays(
    state: RecurringEditState,
    onIntent: (RecurringEditIntent) -> Unit,
) {
    state.draft?.let { PickerOverlays(state, it, onIntent) }
    DeletePlanDialog(
        isVisible = state.isDeleteAsked,
        onConfirm = { onIntent(RecurringEditIntent.DeleteConfirmed) },
        onDismiss = { onIntent(RecurringEditIntent.DeleteDismissed) },
    )
    PeriodAnswerSheet(state = state.sheet, onIntent = { onIntent(RecurringEditIntent.Answer(it)) })
}

@Composable
private fun PickerOverlays(
    state: RecurringEditState,
    draft: RecurringEditDraft,
    onIntent: (RecurringEditIntent) -> Unit,
) {
    // The sheet keeps its rows while it slides out.
    val picker = rememberLastNonNull(state.picker?.takeUnless { it == RecurringPicker.START_DATE })
    if (picker != null) {
        val selectedId =
            when (picker) {
                RecurringPicker.ACCOUNT -> draft.accountId
                RecurringPicker.TO_ACCOUNT -> draft.toAccountId
                else -> draft.categoryId
            }
        val options =
            when (picker) {
                RecurringPicker.ACCOUNT -> accountOptions(state.accounts)
                RecurringPicker.TO_ACCOUNT -> accountOptions(state.accounts).filter { it.id != draft.accountId }
                else -> categoryOptions(state.categories, draft.type, draft.categoryId)
            }
        val title =
            when (picker) {
                RecurringPicker.ACCOUNT -> R.string.cash_entry_account
                RecurringPicker.TO_ACCOUNT -> R.string.cash_entry_to_account
                else -> R.string.cash_entry_category
            }
        PickSheet(
            isVisible = state.picker == picker,
            title = stringResource(title),
            options = options,
            selectedId = selectedId,
            onPick = { onIntent(RecurringEditIntent.DraftChanged(draft.picked(picker, it))) },
            onDismiss = { onIntent(RecurringEditIntent.PickerDismissed) },
            noneLabel =
                stringResource(R.string.cash_entry_no_category).takeIf { picker == RecurringPicker.CATEGORY },
        )
    }
    FinoteDatePicker(
        isVisible = state.picker == RecurringPicker.START_DATE,
        selected = draft.startDate,
        onConfirm = { onIntent(RecurringEditIntent.DraftChanged(draft.copy(startDate = it))) },
        onDismiss = { onIntent(RecurringEditIntent.PickerDismissed) },
        earliest = state.today,
    )
}

private fun RecurringEditDraft.picked(
    picker: RecurringPicker,
    id: String?,
): RecurringEditDraft =
    when (picker) {
        RecurringPicker.ACCOUNT -> id?.let(::withAccount) ?: this
        RecurringPicker.TO_ACCOUNT -> copy(toAccountId = id)
        RecurringPicker.CATEGORY -> copy(categoryId = id)
        RecurringPicker.START_DATE -> this
    }

private fun Resources.text(message: RecurringEditMessage): String =
    when (message) {
        is RecurringEditMessage.Saved -> {
            val date = formatMediumDate(message.nextDueDate, configuration.locales[0])
            getString(R.string.recurring_edit_saved_next, date)
        }

        RecurringEditMessage.Gone -> {
            getString(R.string.recurring_edit_gone)
        }
    }
