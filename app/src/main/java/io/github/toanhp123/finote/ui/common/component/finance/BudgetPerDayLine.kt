package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** What a budget allows per day: one sentence, so the word order follows the language; only the amount is stressed. */
@Composable
fun BudgetPerDayLine(
    perDay: Long,
    modifier: Modifier = Modifier,
) {
    val amount = moneyString(perDay, MoneyKind.Neutral)
    val line = stringResource(R.string.budget_per_day_line, amount)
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

private const val PER_DAY_PREVIEW = 85_000L

@FinotePreviews
@Composable
private fun BudgetPerDayLinePreview() {
    FinotePreviewSurface { BudgetPerDayLine(perDay = PER_DAY_PREVIEW) }
}
