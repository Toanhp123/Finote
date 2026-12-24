package io.github.toanhp123.finote.ui.settings.trash.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.display.DetailLine
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.TrashIntent
import io.github.toanhp123.finote.ui.settings.trash.TrashState
import io.github.toanhp123.finote.ui.settings.trash.logic.trashTitle
import io.github.toanhp123.finote.ui.transactiondetail.component.TransactionLines
import io.github.toanhp123.finote.ui.transactions.component.TransactionIcon
import java.time.ZoneId

/** The details of the open item, with its one action, restore, in the footer. Call it at the screen root. */
@Composable
fun TrashDetailSheet(
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The sheet keeps its content while it slides out.
    val shown = rememberLastNonNull(state.opened?.let { it to state.openedTags })
    val resources = LocalResources.current
    FinoteBottomSheet(
        isVisible = state.opened != null,
        onDismiss = { onIntent(TrashIntent.SheetDismissed) },
        modifier = modifier,
        title = shown?.let { (item, _) -> resources.trashTitle(item, state.categoriesById) },
        titleLeading =
            (shown?.first as? TrashItem.DeletedTransaction)?.transaction?.let {
                { TransactionIcon(it, it.categoryId?.let(state.categoriesById::get)) }
            },
        footer = {
            FinoteButton(
                text = stringResource(R.string.trash_restore),
                onClick = { onIntent(TrashIntent.RestoreClicked) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isRestoring,
            )
        },
    ) {
        val (item, tags) = shown ?: return@FinoteBottomSheet
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            val transaction = (item as? TrashItem.DeletedTransaction)?.transaction
            if (transaction != null) {
                TransactionLines(transaction, tags, state.accountsById, state.categoriesById)
            }
            DetailLine(
                label = stringResource(R.string.trash_deleted_on),
                value =
                    formatMediumDate(
                        item.deletedAt,
                        ZoneId.systemDefault(),
                        LocalConfiguration.current.locales[0],
                    ),
            )
            // Last, above the button whose effect it explains.
            val accountIds = listOfNotNull(transaction?.accountId, transaction?.toAccountId)
            if (accountIds.any { state.accountsById[it]?.deletedAt != null }) {
                Text(
                    text = stringResource(R.string.trash_brings_account),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.body,
                )
            }
        }
    }
}
