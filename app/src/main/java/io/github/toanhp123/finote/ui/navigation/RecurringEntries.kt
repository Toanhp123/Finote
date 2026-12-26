package io.github.toanhp123.finote.ui.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.layout.ScaffoldPadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.settings.recurring.RecurringRoute
import io.github.toanhp123.finote.ui.settings.recurringedit.RecurringEditRoute
import io.github.toanhp123.finote.ui.settings.recurringedit.RecurringEditViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The recurring list, pushed from Settings or a tapped reminder, and the plan form on top of it. [scope] outlives the
 * form, so it shows the message of a closed form.
 */
internal fun EntryProviderScope<NavKey>.recurringEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
    scope: CoroutineScope,
) {
    entry<RecurringSettings> {
        RecurringRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenPlan = { id ->
                val key = EditRecurring(id)
                if (backStack.lastOrNull() != key) backStack.add(key)
            },
            onClose = { backStack.remove(RecurringSettings) },
            contentPadding = padding.list,
        )
    }
    entry<EditRecurring> { key ->
        RecurringEditRoute(
            viewModel =
                hiltViewModel<RecurringEditViewModel, RecurringEditViewModel.Factory>(
                    creationCallback = { it.create(key.id) },
                ),
            snackbarState = snackbarState,
            onClose = { message ->
                backStack.remove(key)
                if (message != null) scope.launch { snackbarState.show(message) }
            },
            contentPadding = padding.page,
        )
    }
}
