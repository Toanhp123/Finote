package io.github.toanhp123.finote.ui.settings.recurringedit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.PickOption

/**
 * One choice among [options], an account or a category of the form. A non-null [noneLabel] adds a first row that
 * picks null. A pick calls [onPick]; the caller closes the sheet.
 */
@Composable
fun PickSheet(
    isVisible: Boolean,
    title: String,
    options: List<PickOption>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    noneLabel: String? = null,
) {
    FinoteBottomSheet(isVisible = isVisible, onDismiss = onDismiss, modifier = modifier, title = title) {
        // The rows escape the sheet padding, then indent so their titles sit at the sheet content edge.
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        val childIndent = rowIndent + FinoteTheme.spacing.lg
        val indentOf = { option: PickOption? -> if (option?.isChild == true) childIndent else rowIndent }
        // The null entry is the "none" row.
        FinoteRowList(
            items = if (noneLabel == null) options else listOf(null) + options,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            indent = indentOf,
            endIndent = rowIndent,
        ) { option ->
            if (option == null) {
                PickerRow(
                    title = noneLabel.orEmpty(),
                    isSelected = selectedId == null,
                    onClick = { onPick(null) },
                    indent = rowIndent,
                    reserveLeading = true,
                    endIndent = rowIndent,
                )
            } else {
                PickerRow(
                    title = displayName(option.name, option.nameKey),
                    isSelected = option.id == selectedId,
                    onClick = { onPick(option.id) },
                    icon = iconRes(option.icon),
                    colorArgb = option.color,
                    indent = indentOf(option),
                    endIndent = rowIndent,
                )
            }
        }
    }
}
