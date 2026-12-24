package io.github.toanhp123.finote.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.transactiondetail.TransactionDetailRoute
import io.github.toanhp123.finote.ui.transactiondetail.TransactionDetailViewModel
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuRequest

/** The read-only sheet of one row, drawn over the list it was tapped in. */
internal fun EntryProviderScope<NavKey>.transactionDetailEntry(
    backStack: MutableList<NavKey>,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
) {
    entry<TransactionDetail>(metadata = SheetSceneStrategy.sheet()) { key ->
        TransactionDetailRoute(
            viewModel =
                hiltViewModel<TransactionDetailViewModel, TransactionDetailViewModel.Factory>(
                    creationCallback = { it.create(key.id) },
                ),
            // By key: a sheet that finishes leaving late must not remove an editor or another detail.
            onClose = { backStack.remove(key) },
            onOpenEditor = { replaceEditor(backStack, it) },
            onOpenMenu = onOpenMenu,
        )
    }
}

/** The row whose menu was asked for. Never saved: a rotation or process death closes the menu. */
@Stable
class TransactionMenuRequests(
    private val backStack: List<NavKey>,
) {
    var current: TransactionMenuRequest? by mutableStateOf(null)
        private set

    fun open(
        id: String,
        source: MenuSource,
    ) {
        // A long press that began before a detail was mounted must not open another row's menu over it.
        val top = backStack.lastOrNull()
        if (top is TransactionDetail && top.id != id) return
        current = TransactionMenuRequest(id, source)
    }

    fun clear() {
        current = null
    }
}

/** The request is dropped when the top of [backStack] changes, so a tap, a tab or an alert cancels a late menu. */
@Composable
fun rememberTransactionMenuRequests(backStack: List<NavKey>): TransactionMenuRequests {
    val requests = remember(backStack) { TransactionMenuRequests(backStack) }
    LaunchedEffect(backStack.lastOrNull()) { requests.clear() }
    return requests
}
