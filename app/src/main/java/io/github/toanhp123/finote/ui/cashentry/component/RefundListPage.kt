package io.github.toanhp123.finote.ui.cashentry.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.RefundLinkUi
import io.github.toanhp123.finote.ui.cashentry.logic.detail
import io.github.toanhp123.finote.ui.cashentry.logic.title
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.finoteRowItems
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * The "Đã hoàn" page: the live refunds linked to the spend, newest first. A row opens that refund in place of the
 * sheet, so [isEnabled] is false while the form has unsaved changes: the rows are off and a hint says why. A refund on
 * an account outside [openableAccountIds] is a plain read-only row, as its editor would close at once.
 */
@Composable
fun RefundListPage(
    refunds: List<RefundLinkUi>,
    isEnabled: Boolean,
    openableAccountIds: Set<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    indent: Dp = FinoteTheme.spacing.none,
    endIndent: Dp = FinoteTheme.spacing.none,
) {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        if (!isEnabled) {
            Text(
                text = stringResource(R.string.refund_save_first),
                modifier = Modifier.padding(start = FinoteTheme.spacing.md + indent, end = FinoteTheme.spacing.md),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
        }
        LazyColumn {
            finoteRowItems(
                refunds,
                hasLeading = false,
                key = { it.id },
                indent = { indent },
                endIndent = endIndent,
            ) { refund ->
                val isOpenable = refund.accountId in openableAccountIds
                FinoteListRow(
                    title = refund.title(resources),
                    modifier =
                        if (isEnabled ||
                            !isOpenable
                        ) {
                            Modifier
                        } else {
                            Modifier.alpha(FinoteTheme.colors.disabledAlpha)
                        },
                    subtitle = refund.detail(moneyString(refund.amount, MoneyKind.Neutral), locale),
                    trailing =
                        if (isOpenable) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                                    tint = FinoteTheme.scheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            null
                        },
                    onClick = if (isEnabled && isOpenable) ({ onPick(refund.id) }) else null,
                    indent = indent,
                    endIndent = endIndent,
                )
            }
        }
    }
}
