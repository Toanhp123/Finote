package io.github.toanhp123.finote.ui.settings.tags.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.settings.tags.TagsSettingsIntent

/** Asks before a tag goes. Its transactions keep their data. Call it at the screen root, beside the body. */
@Composable
fun TagDeleteDialog(
    isVisible: Boolean,
    onIntent: (TagsSettingsIntent) -> Unit,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = stringResource(R.string.tag_delete_confirm),
        confirmText = stringResource(R.string.action_delete),
        onConfirm = { onIntent(TagsSettingsIntent.DeleteConfirmed) },
        onDismiss = { onIntent(TagsSettingsIntent.DeleteDismissed) },
        isDestructive = true,
    )
}
