package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** One fact of a detail sheet: a label over its value, read as one stop. */
@Composable
fun DetailLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    DetailLine(label, modifier) {
        Text(text = value, color = FinoteTheme.scheme.onSurface, style = FinoteTheme.typography.rowTitle)
    }
}

/** A [DetailLine] whose value is not plain text, such as an amount. */
@Composable
fun DetailLine(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(text = label, color = FinoteTheme.scheme.onSurfaceVariant, style = FinoteTheme.typography.fieldLabel)
        value()
    }
}

@FinotePreviews
@Composable
private fun DetailLinePreview() {
    FinotePreviewSurface { DetailLine(label = "Account", value = "Wallet") }
}
