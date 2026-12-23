package io.github.toanhp123.finote.ui.settings.recurring.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.common.rememberLastNonNull

/** Asks before a payment that may already be in the ledger is recorded. It shows while [reasons] is not null. */
@Composable
fun ConfirmRecordDialog(
    reasons: Set<ConfirmReason>?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The dialog keeps its text while it fades out.
    val shown = rememberLastNonNull(reasons).orEmpty()
    val same = shown.count { it is ConfirmReason.SameAmount }
    val text =
        listOfNotNull(
            if (same > 0) pluralStringResource(R.plurals.recurring_confirm_same, same, same) else null,
            if (ConfirmReason.AdjustedAfter in shown) stringResource(R.string.recurring_confirm_adjusted) else null,
        ).joinToString("\n")
    FinoteDialog(
        isVisible = reasons != null,
        title = stringResource(R.string.recurring_confirm_title),
        confirmText = stringResource(R.string.recurring_confirm_accept),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        text = text,
    )
}
