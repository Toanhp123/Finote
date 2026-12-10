package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.DayLabel
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.dayLabel
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

/**
 * The heading of one day in a list: "Today", "Yesterday" or the [date], and the day's [net] when it is not null.
 * The header pads its own sides only: the gaps above and below it are the list's (D3). [transactionDays] puts it above
 * the day's card.
 */
@Composable
fun DayHeader(
    date: LocalDate,
    today: LocalDate,
    net: Long?,
    modifier: Modifier = Modifier,
) {
    val label =
        when (val label = dayLabel(date, today, LocalConfiguration.current.locales[0])) {
            DayLabel.Today -> stringResource(R.string.transactions_today)
            DayLabel.Yesterday -> stringResource(R.string.transactions_yesterday)
            is DayLabel.Date -> label.text
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = FinoteTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.sectionLabel,
        )
        if (net != null) DayNet(net)
    }
}

/**
 * Empty space as tall as a [DayHeader] (with a net when [hasNet]) and the `md` gap under it. A skeleton puts it first,
 * so its first block lands where the first day's card will. It is the header itself, drawn clear, so the height
 * follows the font and its scale.
 */
@Composable
fun DayHeaderSpacer(
    hasNet: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier.padding(bottom = FinoteTheme.spacing.md).alpha(0f).clearAndSetSemantics {}) {
        // LocalDate.EPOCH needs API 34.
        LocalDate.ofEpochDay(0).let { DayHeader(it, it, net = if (hasNet) 0 else null) }
    }
}

// MoneyText writes the sign itself, so a negative net goes in as its absolute value with the Expense kind.
@Composable
private fun DayNet(net: Long) {
    when {
        net > 0 -> MoneyText(net, MoneyKind.Income)
        net < 0 -> MoneyText(Math.negateExact(net), MoneyKind.Expense)
        else -> MoneyText(0, MoneyKind.Neutral)
    }
}

@FinotePreviews
@Composable
private fun DayHeaderPreview() {
    val today = LocalDate.of(2026, 11, 5)
    val older = LocalDate.of(2026, 10, 27)
    val lastYear = LocalDate.of(2025, 11, 5)
    FinotePreviewSurface {
        Column {
            DayHeader(today, today, net = 250_000)
            DayHeader(today.minusDays(1), today, net = -85_000)
            DayHeader(older, today, net = 0)
            DayHeader(lastYear, today, net = null)
        }
    }
}
