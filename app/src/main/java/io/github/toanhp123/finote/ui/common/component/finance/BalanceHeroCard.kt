package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.hairlineBorder
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Card with one big [amount] under [label]. The amount is neutral; the words carry the meaning, so pass the absolute
 * value of an amount that would read as a refund and say so in [label]. A negative [amount] gets its minus sign from
 * the formatter. [body] sits under the amount. [amountColor] defaults to `onSurface`; a state (over budget, say) passes
 * its own, and [label] or [body] carries the state word.
 */
@Composable
fun BalanceHeroCard(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
    amountColor: Color = FinoteTheme.scheme.onSurface,
    body: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(FinoteTheme.shapes.xl)
                .background(FinoteTheme.colors.card)
                .hairlineBorder(FinoteTheme.shapes.xl)
                .padding(FinoteTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(
            text = label,
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.material.labelMedium,
        )
        MoneyText(
            amount = amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge.copy(color = amountColor),
            shrinkToFit = true,
        )
        body?.invoke()
    }
}

@FinotePreviews
@Composable
private fun BalanceHeroCardPreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.overview_spent),
            amount = 2_100_000,
        )
    }
}
