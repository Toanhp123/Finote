package io.github.toanhp123.finote.ui.settings.tags.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.TagEditDialog
import io.github.toanhp123.finote.ui.common.format.tagErrorText
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import io.github.toanhp123.finote.ui.settings.tags.TagsDialog
import io.github.toanhp123.finote.ui.settings.tags.TagsSettingsIntent

/** The add and rename dialog. It shows while [dialog] is set. Call it at the screen root, beside the body. */
@Composable
fun TagFormDialog(
    dialog: TagsDialog.Edit?,
    onIntent: (TagsSettingsIntent) -> Unit,
) {
    // The last dialog stays drawn while it fades out.
    val shown = rememberLastNonNull(dialog)
    TagEditDialog(
        isVisible = dialog != null,
        title = stringResource(if (shown?.id == null) R.string.tag_add else R.string.tag_edit_title),
        name = shown?.draft?.name.orEmpty(),
        color = shown?.draft?.color ?: CategoryPaletteArgb.first(),
        errorText = shown?.let { tagErrorText(it.draft.error, it.draft.hasSaveFailed) },
        onNameChange = { onIntent(TagsSettingsIntent.TagDraftNameChanged(it)) },
        onColorPick = { onIntent(TagsSettingsIntent.TagDraftColorPicked(it)) },
        onSave = { onIntent(TagsSettingsIntent.TagDraftSaved) },
        onDismiss = { onIntent(TagsSettingsIntent.TagDraftDismissed) },
    )
}
