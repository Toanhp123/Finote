package io.github.toanhp123.finote.ui.budgetedit

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.budgetedit.component.BudgetForm
import io.github.toanhp123.finote.ui.budgetedit.component.DeleteBudgetDialog
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val SKELETON_FIELDS = 3

/**
 * The sheet and the dialog of the budget editor. The first save asks for the notification permission here: the sheet
 * stays until the system dialog is answered, because the launcher lives in this composition.
 */
@Composable
fun BudgetEditRoute(
    viewModel: BudgetEditViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.onIntent(BudgetEditIntent.PermissionAnswered)
        }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            BudgetEditEffect.AskNotificationPermission -> {
                // Below Android 13 there is no runtime permission to ask for.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.onIntent(BudgetEditIntent.PermissionAnswered)
                }
            }
        }
    }
    BudgetEditScreen(state = state, onIntent = viewModel::onIntent, onDismissComplete = onClose)
    DeleteBudgetDialog(
        isVisible = state.isDeleteDialogShown,
        onConfirm = { viewModel.onIntent(BudgetEditIntent.DeleteConfirmed) },
        onDismiss = { viewModel.onIntent(BudgetEditIntent.DeleteDismissed) },
    )
}

/**
 * The budget sheet, with no ViewModel, so previews and screenshot tests can draw it. The title is the sheet's; the form
 * error and Save are its footer, which stays out while loading so Save cannot write defaults over the stored values.
 */
@Composable
fun BudgetEditScreen(
    state: BudgetEditState,
    onIntent: (BudgetEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    onDismissComplete: () -> Unit = {},
) {
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        FinoteBottomSheet(
            isVisible = state.isVisible,
            onDismiss = { onIntent(BudgetEditIntent.Dismissed) },
            modifier = modifier,
            title = stringResource(if (state.isEditing) R.string.budget_edit_title else R.string.budget_add),
            onDismissComplete = onDismissComplete,
            footer = if (state.isLoading) null else ({ BudgetFooter(state, onIntent) }),
        ) {
            if (state.isLoading) {
                // The stored values are not here yet: no create defaults flash before an edit. One block per field.
                FieldSkeletons(SKELETON_FIELDS)
            } else {
                BudgetForm(state = state, onIntent = onIntent)
            }
        }
    }
}

/** The form error (it belongs to no field) above Save, so a large font never scrolls it off. */
@Composable
private fun BudgetFooter(
    state: BudgetEditState,
    onIntent: (BudgetEditIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        state.formError?.let {
            // Above Save, inside the sheet: the sheet is its own window, so nothing outside it can be seen.
            Text(
                text = stringResource(it.messageRes()),
                color = FinoteTheme.colors.expense.color,
                style = FinoteTheme.typography.caption,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        FinoteButton(
            text = stringResource(R.string.budget_edit_save),
            onClick = { onIntent(BudgetEditIntent.SaveClicked) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSaving,
            isLoading = state.isSaving,
        )
    }
}

@StringRes
private fun BudgetEditError.messageRes(): Int =
    when (this) {
        BudgetEditError.DUPLICATE -> R.string.budget_error_duplicate
        BudgetEditError.INVALID_CATEGORY -> R.string.budget_error_invalid_category
        BudgetEditError.FAILED -> R.string.budget_error_failed
    }
