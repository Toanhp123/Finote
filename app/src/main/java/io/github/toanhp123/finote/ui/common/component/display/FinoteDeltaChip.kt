package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlin.math.abs
import kotlin.math.sign

private const val UP_ARROW = "▲"
private const val DOWN_ARROW = "▼"
private const val FLAT_ARROW = "\u2013"
private const val PLUS = "+"
private const val MINUS = "\u2212"

/** What the caller thinks of a change; the chip does not guess it. A fall in spending is [Good], in income [Bad]. */
enum class DeltaTone { Good, Bad, Neutral }

/**
 * A small pill for a change: an arrow, the signed [amount] and the [percent], as the caller gives them. The arrow
 * follows the sign of [amount], or of [percent] when [amount] is null; [tone] only sets the color. Zero shows a dash
 * and "no change". Both values are magnitudes in the text, so a negative one never gets a second minus.
 * The chip wraps by whole pieces and grows with the font scale. It is not clickable and reads as one phrase.
 * While amounts are hidden it draws nothing: its arrow, sign and phrase would all give the direction.
 * It has its own content description, so never put it inside a `mergeDescendants` group:
 * the description would replace that group's text for TalkBack.
 */
@Composable
fun FinoteDeltaChip(
    amount: Long?,
    percent: Int?,
    tone: DeltaTone,
    modifier: Modifier = Modifier,
) {
    require(amount != null || percent != null) { "A delta chip needs an amount or a percent" }
    if (LocalAmountsHidden.current) return
    val direction = (amount ?: percent?.toLong() ?: 0L).sign
    val colors = FinoteTheme.colors
    val (background, content) =
        when (tone) {
            DeltaTone.Good -> colors.income.container to colors.income.onContainer
            DeltaTone.Bad -> colors.expense.container to colors.expense.onContainer
            DeltaTone.Neutral -> colors.fill to FinoteTheme.scheme.onSurfaceVariant
        }
    val style =
        FinoteTheme.typography.material.labelMedium
            .copy(color = content)
    val description = deltaDescription(amount, percent, direction)
    Box(
        modifier =
            modifier
                .clearAndSetSemantics { contentDescription = description }
                .background(background, FinoteTheme.shapes.full)
                .heightIn(min = FinoteTheme.sizes.chipHeight)
                .padding(horizontal = FinoteTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = arrowFor(direction), style = style)
            if (direction == 0) {
                Text(text = stringResource(R.string.delta_unchanged), style = style)
            } else {
                if (amount != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = if (direction > 0) PLUS else MINUS, style = style)
                        MoneyText(amount = abs(amount), kind = MoneyKind.Neutral, style = style)
                    }
                }
                if (percent != null) {
                    Text(text = stringResource(R.string.percent, abs(percent)), style = style)
                }
            }
        }
    }
}

// What TalkBack reads for the whole chip.
@Composable
private fun deltaDescription(
    amount: Long?,
    percent: Int?,
    direction: Int,
): String {
    val amountPart = amount?.let { moneyString(abs(it), MoneyKind.Neutral) }
    val percentPart = percent?.let { pluralStringResource(R.plurals.delta_percent_cd, abs(it), abs(it)) }
    val parts =
        if (amountPart != null && percentPart != null) {
            stringResource(R.string.delta_both_cd, amountPart, percentPart)
        } else {
            amountPart ?: percentPart.orEmpty()
        }
    return when {
        direction == 0 -> stringResource(R.string.delta_unchanged)
        direction > 0 -> stringResource(R.string.delta_up_cd, parts)
        else -> stringResource(R.string.delta_down_cd, parts)
    }
}

private fun arrowFor(direction: Int) =
    when {
        direction > 0 -> UP_ARROW
        direction < 0 -> DOWN_ARROW
        else -> FLAT_ARROW
    }

@FinotePreviews
@Composable
private fun FinoteDeltaChipPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteDeltaChip(amount = 120_000, percent = null, tone = DeltaTone.Good)
            FinoteDeltaChip(amount = -45_000, percent = -12, tone = DeltaTone.Bad)
            FinoteDeltaChip(amount = 0, percent = 0, tone = DeltaTone.Neutral)
            FinoteDeltaChip(amount = null, percent = 12, tone = DeltaTone.Good)
        }
    }
}
