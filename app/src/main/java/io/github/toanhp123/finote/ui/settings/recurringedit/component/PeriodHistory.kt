package io.github.toanhp123.finote.ui.settings.recurringedit.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.textRes

/**
 * The last periods of a plan. A tap on an open one calls [onOpen]; [onReopen] takes a skipped one, or a paid one
 * whose row the user linked. A button is off while [isBusy].
 */
@Composable
fun PeriodHistory(
    detail: RecurringPlanDetail,
    isBusy: Boolean,
    onOpen: (periodId: String) -> Unit,
    onReopen: (periodId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (detail.periods.isEmpty()) return
    val locale = LocalConfiguration.current.locales[0]
    FinoteSection(title = stringResource(R.string.recurring_edit_history), modifier = modifier) {
        Column {
            // Said before the tap: taking a converted row away does not turn it back.
            if (detail.plan.type == TransactionType.TRANSFER && detail.unlinkable.isNotEmpty()) {
                FinoteCardInset {
                    Text(
                        text = stringResource(R.string.recurring_period_transfer_note),
                        color = FinoteTheme.scheme.onSurfaceVariant,
                        style = FinoteTheme.typography.caption,
                    )
                }
            }
            FinoteRowList(detail.periods, hasLeading = false) { period ->
                val action = actionRes(period, detail.unlinkable)
                val isOpen = period.status == PeriodStatus.OPEN
                FinoteListRow(
                    title = formatMediumDate(period.dueDate, locale),
                    subtitle = stringResource(period.status.textRes()),
                    trailing =
                        when {
                            isOpen -> {
                                @Composable { Chevron() }
                            }

                            action != null -> {
                                @Composable {
                                    FinoteButton(
                                        text = stringResource(action),
                                        onClick = { onReopen(period.id) },
                                        style = FinoteButtonStyle.Ghost,
                                        enabled = !isBusy,
                                    )
                                }
                            }

                            else -> {
                                null
                            }
                        },
                    onClick = if (isOpen) ({ onOpen(period.id) }) else null,
                )
            }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        modifier = Modifier.size(FinoteTheme.sizes.iconMd),
        tint = FinoteTheme.scheme.onSurfaceVariant,
    )
}

private fun actionRes(
    period: RecurringPeriod,
    unlinkable: Set<String>,
): Int? =
    when {
        period.status == PeriodStatus.SKIPPED -> R.string.recurring_period_reopen
        period.id in unlinkable -> R.string.recurring_period_not_this
        else -> null
    }
