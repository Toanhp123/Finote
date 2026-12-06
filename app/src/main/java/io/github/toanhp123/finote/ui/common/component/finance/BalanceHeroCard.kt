package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.hairlineBorder
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val INCOME_ARROW = "↑"

/**
 * Card with one big [amount] under [label] and two chips: [income] and [net]. Every amount is neutral, so the figures
 * stay one color. The words carry the meaning: pass the absolute value of an amount that would read as a refund and
 * say so in [label]. A negative [net] gets its minus sign from the formatter.
 */
@Composable
fun BalanceHeroCard(
    label: String,
    amount: Long,
    income: Long,
    net: Long,
    modifier: Modifier = Modifier,
) {
    val onSurface = FinoteTheme.scheme.onSurface
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(FinoteTheme.shapes.xl)
                .background(FinoteTheme.colors.card)
                .hairlineBorder(FinoteTheme.shapes.xl)
                .padding(FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(text = label, color = onSurface, style = FinoteTheme.typography.material.labelMedium)
        MoneyText(
            amount = amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge.copy(color = onSurface),
            shrinkToFit = true,
        )
        // The column gap (xs) plus this makes `sm` between the amount and the chips.
        FlowRow(
            modifier = Modifier.padding(top = FinoteTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            HeroChip(label = stringResource(R.string.balance_income), amount = income, arrow = INCOME_ARROW)
            HeroChip(label = stringResource(R.string.balance_net), amount = net)
        }
    }
}

@Composable
private fun HeroChip(
    label: String,
    amount: Long,
    arrow: String? = null,
) {
    val onSurface = FinoteTheme.scheme.onSurface
    Row(
        modifier =
            Modifier
                .clip(FinoteTheme.shapes.full)
                .background(FinoteTheme.colors.fill)
                .padding(horizontal = FinoteTheme.spacing.md, vertical = FinoteTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The arrow is a glyph; the label next to it says the same in words.
        if (arrow != null) {
            Text(
                text = arrow,
                modifier = Modifier.clearAndSetSemantics {},
                color = onSurface,
                style = FinoteTheme.typography.amountSmall,
            )
        }
        Text(text = label, color = onSurface, style = FinoteTheme.typography.material.labelMedium)
        MoneyText(
            amount = amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountSmall.copy(color = onSurface),
            // At a large font the chip outgrows the card; the amount shrinks instead of clipping.
            shrinkToFit = true,
        )
    }
}

@FinotePreviews
@Composable
private fun BalanceHeroCardPreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.overview_spent),
            amount = 2_100_000,
            income = 15_000_000,
            net = 12_900_000,
        )
    }
}
