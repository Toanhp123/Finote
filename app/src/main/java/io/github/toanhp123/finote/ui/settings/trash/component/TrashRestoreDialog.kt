package io.github.toanhp123.finote.ui.settings.trash.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.TrashIntent
import io.github.toanhp123.finote.ui.transactiondetail.logic.accountName

/** Asks before a restore that may give wrong money, one sentence per reason. It shows while [warnings] has any. */
@Composable
fun TrashRestoreDialog(
    warnings: Set<RestoreWarning>,
    accountsById: Map<String, Account>,
    onIntent: (TrashIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The dialog keeps its sentences while it fades out.
    val shown = rememberLastNonNull(warnings.takeIf { it.isNotEmpty() })
    FinoteDialog(
        isVisible = warnings.isNotEmpty(),
        title = stringResource(R.string.trash_restore),
        confirmText = stringResource(R.string.trash_restore),
        onConfirm = { onIntent(TrashIntent.RestoreConfirmed) },
        onDismiss = { onIntent(TrashIntent.RestoreCancelled) },
        modifier = modifier,
    ) {
        // Not fill: the buttons below keep their room when the sentences outgrow the dialog.
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
        ) {
            shown.orEmpty().forEach {
                Text(
                    text = sentence(it, accountsById),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.body,
                )
            }
        }
    }
}

@Composable
private fun sentence(
    warning: RestoreWarning,
    accountsById: Map<String, Account>,
): String {
    val resources = LocalResources.current
    return when (warning) {
        is RestoreWarning.CorrectedAfter -> {
            pluralStringResource(R.plurals.trash_warn_corrected, warning.count, warning.count)
        }

        is RestoreWarning.MergedAfter -> {
            pluralStringResource(R.plurals.trash_warn_merged, warning.count, warning.count)
        }

        is RestoreWarning.IsCorrection -> {
            pluralStringResource(R.plurals.trash_warn_correction, warning.count, warning.count)
        }

        is RestoreWarning.PeriodAnswered -> {
            pluralStringResource(R.plurals.trash_warn_period, warning.count, warning.count)
        }

        is RestoreWarning.SameBankAccount -> {
            stringResource(
                R.string.trash_warn_same_bank,
                resources.accountName(accountsById, warning.returningId),
                resources.accountName(accountsById, warning.otherId),
            )
        }
    }
}
