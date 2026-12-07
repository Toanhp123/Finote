package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.DayLabel
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.dayLabel
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

/**
 * The heading of one day in a transaction list: "Today", "Yesterday" or the date, and with [showNet] the day's net.
 * The header pads its own sides. [transactionDays] puts it above the day's card.
 */
@Composable
fun DayHeader(
    day: TransactionDay,
    today: LocalDate,
    showNet: Boolean,
    modifier: Modifier = Modifier,
) {
    val label =
        when (val label = dayLabel(day.date, today, LocalConfiguration.current.locales[0])) {
            DayLabel.Today -> stringResource(R.string.transactions_today)
            DayLabel.Yesterday -> stringResource(R.string.transactions_yesterday)
            is DayLabel.Date -> label.text
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = FinoteTheme.spacing.lg, vertical = FinoteTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.sectionLabel,
        )
        if (showNet) DayNet(day.net)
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
            DayHeader(TransactionDay(date = today, net = 250_000, transactions = emptyList()), today, showNet = true)
            DayHeader(
                TransactionDay(date = today.minusDays(1), net = -85_000, transactions = emptyList()),
                today,
                showNet = true,
            )
            DayHeader(
                TransactionDay(date = older, net = 0, transactions = emptyList()),
                today,
                showNet = true,
            )
            DayHeader(
                TransactionDay(date = lastYear, net = 120_000, transactions = emptyList()),
                today,
                showNet = false,
            )
        }
    }
}
