package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.PickerRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.search.logic.labelRes

/** The four time choices; a pick calls [onPick], and "Clear filter" calls [onClear] (back to all time). */
@Composable
fun TimePickerSheet(
    isVisible: Boolean,
    selected: SearchTime,
    onPick: (SearchTime) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteBottomSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        modifier = modifier,
        footer = {
            FinoteButton(
                text = stringResource(R.string.search_clear),
                onClick = onClear,
                modifier = Modifier.fillMaxWidth().padding(top = FinoteTheme.spacing.sm),
                style = FinoteButtonStyle.Secondary,
            )
        },
    ) {
        Text(
            text = stringResource(R.string.search_time),
            modifier = Modifier.padding(bottom = FinoteTheme.spacing.sm).semantics { heading() },
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.material.titleLarge,
        )
        // The rows escape the sheet padding, then indent so their titles sit at the sheet content edge.
        val rowIndent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
        FinoteRowList(
            items = SearchTime.entries,
            modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            hasLeading = false,
            indent = { rowIndent },
        ) { time ->
            PickerRow(
                title = stringResource(time.labelRes()),
                isSelected = time == selected,
                onClick = { onPick(time) },
                indent = rowIndent,
            )
        }
    }
}
