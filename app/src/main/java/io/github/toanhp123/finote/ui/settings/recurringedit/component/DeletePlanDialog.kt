package io.github.toanhp123.finote.ui.settings.recurringedit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog

/** Asks before a plan goes, and says that the rows it paid stay. */
@Composable
fun DeletePlanDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.recurring_delete_title),
        confirmText = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        text = stringResource(R.string.recurring_delete_text),
        isDestructive = true,
    )
}
