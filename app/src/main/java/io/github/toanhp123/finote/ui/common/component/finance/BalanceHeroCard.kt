package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.hairlineBorder
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

private const val INCOME_ARROW = "↑"

/**
 * Card with one big [amount] under [label] and two quiet lines: [income] and [net]. Every amount is neutral, so the
 * figures stay one color. The words carry the meaning: pass the absolute value of an amount that would read as a
 * refund and say so in [label]. A negative [net] gets its minus sign from the formatter.
 * [month] is the month the figures belong to: when it changes, [amount] slides up for a later month and down for an
 * earlier one; null never slides. A [footer] sits under a hairline, edge to edge, so a clickable one can reach the
 * card's corners. [body] sits between the amount and the secondary figures. [amountColor] defaults to
 * `onSurface`; a state (over budget, say) passes its own, and [body] carries the state word.
 */
@Composable
fun BalanceHeroCard(
    label: String,
    amount: Long,
    income: Long,
    net: Long,
    modifier: Modifier = Modifier,
    month: YearMonth? = null,
    footer: (@Composable () -> Unit)? = null,
    amountColor: Color = FinoteTheme.scheme.onSurface,
    body: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(FinoteTheme.shapes.xl)
                .background(FinoteTheme.colors.card)
                .hairlineBorder(FinoteTheme.shapes.xl),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(FinoteTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        ) {
            Text(
                text = label,
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.material.labelMedium,
            )
            SlidingAmount(amount = amount, month = month, color = amountColor)
            body?.invoke()
            // The column gap (xs) plus this makes `sm` between the amount and the secondary figures.
            FlowRow(
                modifier = Modifier.padding(top = FinoteTheme.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                HeroFigure(label = stringResource(R.string.balance_income), amount = income, arrow = INCOME_ARROW)
                HeroFigure(label = stringResource(R.string.balance_net), amount = net)
            }
        }
        if (footer != null) {
            Box(Modifier.fillMaxWidth().height(FinoteTheme.sizes.border).background(FinoteTheme.colors.hairline))
            footer()
        }
    }
}

private data class MonthAmount(
    val month: YearMonth?,
    val amount: Long,
)

@Composable
private fun SlidingAmount(
    amount: Long,
    month: YearMonth?,
    color: Color,
) {
    MonthSlideContent(target = MonthAmount(month, amount), monthOf = { it.month }, label = "heroAmount") { figure ->
        MoneyText(
            amount = figure.amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge.copy(color = color),
            shrinkToFit = true,
        )
    }
}

@Composable
private fun HeroFigure(
    label: String,
    amount: Long,
    arrow: String? = null,
) {
    val secondary = FinoteTheme.scheme.onSurfaceVariant
    Row(
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The arrow is a glyph; the label next to it says the same in words.
        if (arrow != null) {
            Text(
                text = arrow,
                modifier = Modifier.clearAndSetSemantics {},
                color = secondary,
                style = FinoteTheme.typography.material.labelMedium,
            )
        }
        Text(text = label, color = secondary, style = FinoteTheme.typography.material.labelMedium)
        MoneyText(
            amount = amount,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountSmall.copy(color = secondary),
            // At a large font the figure outgrows the card; the amount shrinks instead of clipping.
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
