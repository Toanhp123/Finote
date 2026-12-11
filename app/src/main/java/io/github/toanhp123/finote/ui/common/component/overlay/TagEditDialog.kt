package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.ColorPicker
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

// Matches the domain's name limit; this component does not import the tag domain, so the number is repeated.
private const val MAX_NAME_LENGTH = 40

/**
 * The dialog that names and colors a tag. It is stateless: the caller keeps [name] and [color], and turns a refusal
 * or a storage failure into [errorText]. The content scrolls, so the field and every swatch stay reachable at a large
 * font with the keyboard open.
 */
@Composable
fun TagEditDialog(
    isVisible: Boolean,
    title: String,
    name: String,
    color: Int,
    errorText: String?,
    onNameChange: (String) -> Unit,
    onColorPick: (Int) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteDialog(
        isVisible = isVisible,
        title = title,
        confirmText = stringResource(R.string.action_save),
        onConfirm = onSave,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        TagFields(name, color, errorText, onNameChange, onColorPick)
    }
}

@Composable
private fun ColumnScope.TagFields(
    name: String,
    color: Int,
    errorText: String?,
    onNameChange: (String) -> Unit,
    onColorPick: (Int) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val isPreview = LocalInspectionMode.current
    // The field is composed only while the dialog shows, so focus follows each open. A preview has no keyboard.
    LaunchedEffect(focusRequester) { if (!isPreview) focusRequester.requestFocusAfterOpen() }
    Column(
        // Not fill: the buttons below keep their room when the content outgrows the dialog.
        modifier =
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                // The scroll clips at the last swatch row, which would cut the 4dp of its 48dp touch target below it.
                // A dialog is not a form or a sheet, so it keeps its own `xs`. It also shows when the dialog does not
                // scroll: accepted.
                .padding(bottom = FinoteTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        FinoteTextField(
            value = name,
            onValueChange = onNameChange,
            label = stringResource(R.string.tag_name),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            errorText = errorText,
            maxLength = MAX_NAME_LENGTH,
        )
        ColorPicker(selected = color, onPick = onColorPick)
    }
}

@FinotePreviews
@Composable
private fun TagEditDialogEmptyPreview() {
    FinotePreviewSurface {
        TagEditDialog(
            isVisible = true,
            title = "Add tag",
            name = "",
            color = CategoryPaletteArgb.first(),
            errorText = null,
            onNameChange = {},
            onColorPick = {},
            onSave = {},
            onDismiss = {},
        )
    }
}

@FinotePreviews
@Composable
private fun TagEditDialogTakenPreview() {
    FinotePreviewSurface {
        TagEditDialog(
            isVisible = true,
            title = "Add tag",
            name = "Tet",
            color = CategoryPaletteArgb[2],
            errorText = "A tag with this name already exists",
            onNameChange = {},
            onColorPick = {},
            onSave = {},
            onDismiss = {},
        )
    }
}
