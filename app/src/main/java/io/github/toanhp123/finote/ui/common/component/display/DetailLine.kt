package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * One fact of a detail sheet: a label and its value, read as one stop. Side by side, or the value under the label when
 * one line cannot hold both.
 */
@Composable
fun DetailLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    DetailLine(label, modifier) {
        Text(text = value, color = FinoteTheme.scheme.onSurface, style = FinoteTheme.typography.body)
    }
}

/** A [DetailLine] whose value is not plain text, such as an amount. It must start with a text. */
@Composable
fun DetailLine(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    val spacing = FinoteTheme.spacing
    Layout(
        content = {
            Text(text = label, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.body)
            Column { value() }
        },
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) { (labelSlot, valueSlot), constraints ->
        val width = constraints.maxWidth
        val needed =
            labelSlot.maxIntrinsicWidth(constraints.maxHeight) + spacing.lg.roundToPx() +
                valueSlot.maxIntrinsicWidth(constraints.maxHeight)
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val labelBox = labelSlot.measure(loose)
        val valueBox = valueSlot.measure(loose)
        if (needed <= width) {
            // The first lines share a baseline, also when the value has several lines.
            val labelLine = labelBox[FirstBaseline]
            val valueLine = valueBox[FirstBaseline]
            val line = maxOf(labelLine, valueLine)
            val height = maxOf(line - labelLine + labelBox.height, line - valueLine + valueBox.height)
            layout(width, height) {
                labelBox.placeRelative(0, line - labelLine)
                valueBox.placeRelative(width - valueBox.width, line - valueLine)
            }
        } else {
            val top = labelBox.height + spacing.xs.roundToPx()
            layout(width, top + valueBox.height) {
                labelBox.placeRelative(0, 0)
                valueBox.placeRelative(0, top)
            }
        }
    }
}

@FinotePreviews
@Composable
private fun DetailLinePreview() {
    FinotePreviewSurface { DetailLine(label = "Account", value = "Wallet") }
}
