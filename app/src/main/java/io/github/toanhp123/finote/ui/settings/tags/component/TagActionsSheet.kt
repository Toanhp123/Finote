package io.github.toanhp123.finote.ui.settings.tags.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.tags.TagsSettingsIntent

/**
 * What a tag allows: edit, archive or restore, delete. It shows while [tag] is set; every action also calls
 * [onDismiss], so the sheet leaves as the dialog or the write begins. Call it at the screen root.
 */
@Composable
fun TagActionsSheet(
    tag: Tag?,
    onIntent: (TagsSettingsIntent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The sheet keeps its content while it slides out.
    val shown = rememberLastNonNull(tag)
    FinoteBottomSheet(
        isVisible = tag != null,
        onDismiss = onDismiss,
        modifier = modifier,
        title = shown?.name,
    ) {
        if (shown == null) return@FinoteBottomSheet
        val archiveText = if (shown.isArchived) R.string.tag_action_unarchive else R.string.tag_action_archive
        // The actions are the sheet's content (a menu), not a footer: a footer under empty content would leave the
        // sheet holding only a title. Stacked buttons of one group sit `sm` apart; the danger action is its
        // own group, `xl` below.
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl)) {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                Action(R.string.tag_edit_title, FinoteButtonStyle.Secondary) {
                    onIntent(TagsSettingsIntent.EditClicked(shown.id))
                    onDismiss()
                }
                Action(archiveText, FinoteButtonStyle.Secondary) {
                    onIntent(TagsSettingsIntent.ArchiveClicked(shown.id))
                    onDismiss()
                }
            }
            Action(R.string.tag_action_delete, FinoteButtonStyle.Danger) {
                onIntent(TagsSettingsIntent.DeleteClicked(shown.id))
                onDismiss()
            }
        }
    }
}

@Composable
private fun Action(
    @StringRes textRes: Int,
    style: FinoteButtonStyle,
    onClick: () -> Unit,
) {
    FinoteButton(
        text = stringResource(textRes),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        style = style,
    )
}
