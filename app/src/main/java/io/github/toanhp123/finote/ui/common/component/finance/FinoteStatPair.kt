package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val NO_VALUE = "\u2014"
private const val STACK_FONT_SCALE = 1.5f

/**
 * Two labeled amounts side by side in equal columns; at a large font (from 1.5) they stack, so a long amount keeps
 * the full width. Each amount shrinks to fit its column. A null amount shows a dash and reads "no data".
 * Label and amount read as one TalkBack stop; the badge is its own stop, because a chip has its own description.
 */
@Composable
fun FinoteStatPair(
    first: StatItem,
    second: StatItem,
    modifier: Modifier = Modifier,
) {
    val gap = FinoteTheme.spacing.md
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
            StatColumn(first, Modifier.fillMaxWidth())
            StatColumn(second, Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
            StatColumn(first, Modifier.weight(1f))
            StatColumn(second, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatColumn(
    item: StatItem,
    modifier: Modifier = Modifier,
) {
    val typography = FinoteTheme.typography
    val noData = stringResource(R.string.stat_no_value_cd)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        ) {
            Text(text = item.label, style = typography.caption, color = FinoteTheme.scheme.onSurfaceVariant)
            if (item.amount != null) {
                MoneyText(
                    amount = item.amount,
                    kind = MoneyKind.Neutral,
                    style = typography.amountMedium,
                    shrinkToFit = true,
                )
            } else {
                // Text, not a content description: a description would replace the label in the merged stop.
                Text(
                    text = NO_VALUE,
                    style = typography.amountMedium,
                    color = FinoteTheme.scheme.onSurface,
                    modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(noData) },
                )
            }
        }
        item.badge?.invoke()
    }
}

/** One half of a [FinoteStatPair]: a [label], an [amount] in VND (null for no data) and a [badge] under them. */
data class StatItem(
    val label: String,
    val amount: Long?,
    val badge: (@Composable () -> Unit)? = null,
) {
    // The amount must never reach a log or crash report.
    override fun toString() = "StatItem(label=$label)"
}

private const val PREVIEW_SPENT = 4_200_000L
private const val PREVIEW_LAST = 3_100_000L
private const val PREVIEW_RISE = 1_100_000L

@FinotePreviews
@Composable
private fun FinoteStatPairPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteStatPair(
                first =
                    StatItem(
                        label = "This month",
                        amount = PREVIEW_SPENT,
                        badge = { FinoteDeltaChip(amount = PREVIEW_RISE, percent = null, tone = DeltaTone.Bad) },
                    ),
                second = StatItem(label = "Last month", amount = PREVIEW_LAST),
            )
            FinoteStatPair(
                first = StatItem(label = "This month", amount = PREVIEW_SPENT),
                second = StatItem(label = "Last month", amount = null),
            )
        }
    }
}
