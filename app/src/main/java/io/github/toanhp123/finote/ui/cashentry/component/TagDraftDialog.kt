package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.TagDraft
import io.github.toanhp123.finote.ui.common.component.overlay.TagEditDialog
import io.github.toanhp123.finote.ui.common.format.tagErrorText
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

/** The new-tag dialog of the sheet. It shows while [draft] is set. Call it at the screen root, beside the sheet. */
@Composable
fun TagDraftDialog(
    draft: TagDraft?,
    onIntent: (CashEntryIntent) -> Unit,
) {
    // The last draft stays in the dialog while it fades out.
    val shown = rememberLastNonNull(draft)
    TagEditDialog(
        isVisible = draft != null,
        title = stringResource(R.string.tag_add),
        name = shown?.name.orEmpty(),
        color = shown?.color ?: CategoryPaletteArgb.first(),
        errorText = shown?.let { tagErrorText(it.error, it.hasSaveFailed) },
        onNameChange = { onIntent(CashEntryIntent.TagDraftNameChanged(it)) },
        onColorPick = { onIntent(CashEntryIntent.TagDraftColorPicked(it)) },
        onSave = { onIntent(CashEntryIntent.TagDraftSaved) },
        onDismiss = { onIntent(CashEntryIntent.TagDraftDismissed) },
    )
}
