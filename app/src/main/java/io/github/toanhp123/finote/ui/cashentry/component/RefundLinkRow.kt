package io.github.toanhp123.finote.ui.cashentry.component

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryIntent
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.cashentry.RefundLinkUi
import io.github.toanhp123.finote.ui.cashentry.logic.detail
import io.github.toanhp123.finote.ui.cashentry.logic.title
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.fieldSurface
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val LINK_MAX_LINES = 2

/**
 * The "Hoàn cho" line of a refund, with the actions of an edited one. A refund mode shows the original read-only. An
 * edited refund opens its original (off while the form has unsaved changes, with a hint) or, when unlinked, the picker.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefundLinkRow(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val link = state.refundLink
    val isEdit = state.shouldShowRefundActions
    // An original on an unusable account is shown, not opened: its editor would close at once.
    val isButton = isEdit && (link == null || state.canOpen(link))
    val isBlocked = isButton && link != null && state.isDirty
    // `sm` between the field and the action chips, as between the chips; `xs` inside the field (label, card, hint).
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Text(
                text = stringResource(R.string.refund_for),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.fieldLabel,
            )
            LinkField(
                link = link,
                isClickable = isButton && !isBlocked && !state.isSaving,
                isButton = isButton,
                onClick = { onIntent(CashEntryIntent.RefundLinkClicked) },
            )
            if (isBlocked) {
                Text(
                    text = stringResource(R.string.refund_save_first),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
        if (isEdit) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            ) {
                if (link != null) {
                    RefundAction(R.string.refund_change, CashEntryIntent.ChangeRefundLinkClicked, state, onIntent)
                    RefundAction(R.string.refund_unlink, CashEntryIntent.UnlinkRefundClicked, state, onIntent)
                }
                RefundAction(R.string.refund_not, CashEntryIntent.NotRefundClicked, state, onIntent)
            }
        }
    }
}

@Composable
private fun RefundAction(
    @StringRes textRes: Int,
    intent: CashEntryIntent,
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
) {
    FinoteButton(
        text = stringResource(textRes),
        onClick = { onIntent(intent) },
        style = FinoteButtonStyle.Secondary,
        enabled = !state.isSaving,
    )
}

@Composable
private fun LinkField(
    link: RefundLinkUi?,
    isClickable: Boolean,
    isButton: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.refund_for)
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val title = link?.title(resources) ?: stringResource(R.string.refund_unlinked)
    // The detail has its own line, so a large font never cuts the date off the title's end.
    val detail = link?.detail(moneyString(link.amount, MoneyKind.Neutral), locale)
    val action = stringResource(R.string.refund_link)
    // An unlinked edited refund offers "Gắn" at the end; a linked one a chevron; a read-only line shows neither.
    val text = if (detail == null) title else "$title · $detail"
    val description = if (isButton && link == null) "$label, $text, $action" else "$label, $text"
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .alpha(if (isButton && !isClickable) FinoteTheme.colors.disabledAlpha else 1f)
                .fieldSurface()
                // The refund mode's line, and the line of an original that cannot open, is a plain read-only field.
                .then(
                    if (isButton) {
                        Modifier.clickable(
                            enabled = isClickable,
                            role = Role.Button,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ).clearAndSetSemantics { contentDescription = description }
                .padding(horizontal = FinoteTheme.spacing.md, vertical = FinoteTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.fieldText,
                maxLines = LINK_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.rowSubtitle,
                )
            }
        }
        when {
            isButton && link == null -> {
                Text(text = action, color = FinoteTheme.scheme.primary, style = FinoteTheme.typography.fieldText)
            }

            isButton -> {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = FinoteTheme.scheme.onSurfaceVariant,
                )
            }
        }
    }
}
