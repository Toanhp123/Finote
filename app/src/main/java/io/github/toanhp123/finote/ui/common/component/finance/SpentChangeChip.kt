package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.PeriodChange
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A change in spending: more is bad news, less is good. It has [FinoteDeltaChip]'s rules on semantics. */
@Composable
fun SpentChangeChip(
    change: PeriodChange,
    modifier: Modifier = Modifier,
) {
    val tone =
        when {
            change.amount == 0L -> DeltaTone.Neutral
            change.amount > 0 -> DeltaTone.Bad
            else -> DeltaTone.Good
        }
    FinoteDeltaChip(amount = change.amount, percent = change.percent, tone = tone, modifier = modifier)
}

@FinotePreviews
@Composable
private fun SpentChangeChipPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            SpentChangeChip(PeriodChange(amount = 500_000, percent = 33))
            SpentChangeChip(PeriodChange(amount = -500_000, percent = null))
        }
    }
}
