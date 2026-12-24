package io.github.toanhp123.finote.ui.settings.trash.component

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteContextMenu
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteMenuItem
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.settings.trash.TrashIntent
import io.github.toanhp123.finote.ui.settings.trash.TrashMenuRequest

/** The actions of one row of the trash. A null [request] closes the menu; [onDismiss] asks for that. */
@Composable
fun TrashRowMenu(
    request: TrashMenuRequest?,
    onIntent: (TrashIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    // The menu keeps its row while it leaves.
    val shown = rememberLastNonNull(request) ?: return

    fun item(
        @DrawableRes iconRes: Int,
        label: String,
        intent: TrashIntent,
    ) = FinoteMenuItem(
        iconRes = iconRes,
        label = label,
        onClick = {
            onDismiss()
            onIntent(intent)
        },
    )
    FinoteContextMenu(
        isVisible = request != null,
        source = shown.source,
        items =
            listOf(
                item(
                    R.drawable.ic_undo,
                    stringResource(R.string.trash_restore),
                    TrashIntent.RowRestoreClicked(shown.key),
                ),
                item(
                    R.drawable.ic_check_circle,
                    stringResource(R.string.trash_long_click),
                    TrashIntent.RowSelected(shown.key),
                ),
            ),
        onDismiss = onDismiss,
    )
}
