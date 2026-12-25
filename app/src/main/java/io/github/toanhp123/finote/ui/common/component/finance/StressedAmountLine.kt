package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A small sentence with one [amount] of it stressed. The sentence is whole, so its word order follows the language. */
@Composable
fun StressedAmountLine(
    line: String,
    amount: String,
    modifier: Modifier = Modifier,
) {
    val stress = SpanStyle(color = FinoteTheme.scheme.onSurface, fontWeight = FontWeight.SemiBold)
    Text(
        text =
            buildAnnotatedString {
                append(line)
                val start = line.indexOf(amount)
                if (start >= 0) addStyle(stress, start, start + amount.length)
            },
        modifier = modifier,
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.caption,
    )
}

@FinotePreviews
@Composable
private fun StressedAmountLinePreview() {
    FinotePreviewSurface { StressedAmountLine(line = "About 85,000 per day", amount = "85,000") }
}
