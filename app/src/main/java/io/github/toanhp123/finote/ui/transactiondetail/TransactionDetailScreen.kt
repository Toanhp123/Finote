package io.github.toanhp123.finote.ui.transactiondetail

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.ui.cashentry.logic.title
import io.github.toanhp123.finote.ui.cashentry.logic.toLinkUi
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactiondetail.component.TransactionExtras
import io.github.toanhp123.finote.ui.transactiondetail.component.TransactionLines
import io.github.toanhp123.finote.ui.transactions.component.TransactionIcon
import io.github.toanhp123.finote.ui.transactions.logic.transactionTitle

@Composable
fun TransactionDetailRoute(
    viewModel: TransactionDetailViewModel,
    onClose: () -> Unit,
    onOpenEditor: (NavKey) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) {
        when (it) {
            TransactionDetailEffect.Close -> onClose()
            is TransactionDetailEffect.OpenEditor -> onOpenEditor(it.key)
        }
    }
    TransactionDetailScreen(state, viewModel::onIntent, onDismissComplete = onClose, onOpenMenu = onOpenMenu)
}

/**
 * The read-only sheet of one row: its name and amount, then what the row leaves out, ⋮ for its actions and the one
 * button that edits it.
 */
@Composable
fun TransactionDetailScreen(
    state: TransactionDetailState,
    onIntent: (TransactionDetailIntent) -> Unit,
    onDismissComplete: () -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val opened = state.opened
    val category =
        opened
            ?.transaction
            ?.categoryId
            ?.let(state.categoriesById::get)
    val title = opened?.let { resources.transactionTitle(it.transaction, category) }
    val actions = opened?.actions.orEmpty()
    FinoteBottomSheet(
        isVisible = state.isVisible,
        onDismiss = { onIntent(TransactionDetailIntent.Dismissed) },
        modifier = modifier,
        title = title,
        titleLeading = opened?.let { { TransactionIcon(it.transaction, category) } },
        titleTrailing =
            if (opened != null && title != null && actions.isNotEmpty()) {
                { MenuButton(title, onOpenMenu = { onOpenMenu(opened.transaction.id, it) }) }
            } else {
                null
            },
        onDismissComplete = onDismissComplete,
        footer =
            if (TransactionAction.EDIT in actions) {
                {
                    FinoteButton(
                        text = stringResource(R.string.action_edit),
                        onClick = { onIntent(TransactionDetailIntent.EditClicked) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                null
            },
    ) {
        when {
            state.hasError -> FinoteErrorState(onRetry = { onIntent(TransactionDetailIntent.RetryClicked) })
            opened == null -> FinoteSkeletonList(PaddingValues(), itemHeight = FinoteTheme.sizes.touchTarget)
            else -> Details(state, opened)
        }
    }
}

@Composable
private fun MenuButton(
    label: String,
    onOpenMenu: (MenuSource) -> Unit,
) {
    // A button is not lifted: its menu only dims the sheet.
    val source = rememberMenuSource(label, isLiftable = false)
    FinoteIconButton(
        iconRes = R.drawable.ic_more_vert,
        contentDescription = stringResource(R.string.menu_open),
        onClick = { onOpenMenu(source) },
        modifier = Modifier.menuSource(source),
    )
}

@Composable
private fun Details(
    state: TransactionDetailState,
    opened: OpenedTransaction,
) {
    val resources = LocalResources.current
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        TransactionLines(
            transaction = opened.transaction,
            tags = state.tags,
            accountsById = state.accountsById,
            categoriesById = state.categoriesById,
            extras =
                TransactionExtras(
                    isPaired = opened.isPaired,
                    refundedTotal = opened.refundedTotal,
                    originalTitle = originalTitle(resources, state, opened),
                    source = state.source,
                ),
        )
        // In the place of Edit.
        if (opened.actions.isEmpty()) {
            Text(
                text = stringResource(R.string.transaction_detail_read_only),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.body,
            )
        }
    }
}

private fun originalTitle(
    resources: Resources,
    state: TransactionDetailState,
    opened: OpenedTransaction,
): String? =
    opened.original
        ?.toLinkUi(state.categoriesById.values.toList())
        ?.title(resources)
