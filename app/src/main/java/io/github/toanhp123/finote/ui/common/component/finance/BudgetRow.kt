package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.display.FinoteSwipeRow
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.leftOf
import io.github.toanhp123.finote.ui.common.format.overByOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.Month
import java.time.YearMonth
import kotlin.math.roundToInt

// From this font scale the state text goes under the name: beside it, the name would get a sliver of the line.
private const val STACK_FONT_SCALE = 2f

// Below that scale the state text takes at most this share of the line: a long one wraps, the name keeps the rest.
private const val STATE_MAX_SHARE = 0.6f

// The most width the content may take is [share] of what the parent offers; it wraps inside that.
private fun Modifier.limitWidth(share: Float) =
    layout { measurable, constraints ->
        val max = (constraints.maxWidth * share).roundToInt().coerceAtLeast(constraints.minWidth)
        val placeable = measurable.measure(constraints.copy(maxWidth = max))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/**
 * One budget as a row of a card list: it draws no card of its own. The row opens its report. [onLongClick] gets the row
 * as the source of its menu; a swipe calls [onDelete] or [onEdit] and the row comes back, because a delete asks first.
 * All three are null in a past month. [leading] is the icon in front of [title]. [marker] (0..1) is where today sits
 * on the bar. It is not a `FinoteListRow` because its bar and figures sit under the title line.
 */
@Composable
fun BudgetRow(
    status: BudgetStatus,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    marker: Float? = null,
    onLongClick: ((MenuSource) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val spacing = FinoteTheme.spacing
    val onSwipe: ((RowSwipe) -> Unit)? =
        onDelete?.let { delete ->
            { swipe ->
                swipe.outcome = RowSwipe.Outcome.RETURNED
                delete()
            }
        }
    FinoteSwipeRow(onSwipe = onSwipe, onEdit = onEdit) {
        var node = modifier.fillMaxWidth().then(rowModifier)
        var longClick: (() -> Unit)? = null
        if (onLongClick != null) {
            val source = rememberMenuSource(title)
            node = node.menuSource(source)
            longClick = {
                onLongPressed()
                onLongClick(source)
            }
        }
        Row(
            modifier =
                node
                    .combinedClickable(
                        enabled = isEnabled,
                        role = Role.Button,
                        onLongClickLabel = if (longClick != null) stringResource(R.string.menu_open) else null,
                        onLongClick = longClick,
                        onClick = onClick,
                    ).padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                NameAndLeft(title = title, status = status)
                FinoteProgressBar(fraction = fractionOf(status), tone = toneOf(status.state), marker = marker)
                BudgetSmallPrint(status)
            }
        }
    }
}

@Composable
private fun NameAndLeft(
    title: String,
    status: BudgetStatus,
) {
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Name(title)
            LeftText(status)
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            Name(title, Modifier.weight(1f))
            LeftText(status, Modifier.limitWidth(STATE_MAX_SHARE))
        }
    }
}

@Composable
private fun Name(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        modifier = modifier,
        color = FinoteTheme.scheme.onSurface,
        style = FinoteTheme.typography.rowTitle,
    )
}

/** "Left X" (0 when used up), or the minus amount once over. A large font wraps it instead of clipping the number. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeftText(
    status: BudgetStatus,
    modifier: Modifier = Modifier,
) {
    val overBy = overByOf(status)
    val color = stateColor(status.state)
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (overBy == null) {
            Text(stringResource(R.string.budget_left), color = color, style = FinoteTheme.typography.rowSubtitle)
        }
        MoneyText(
            amount = if (overBy != null) Math.negateExact(overBy) else leftOf(status) ?: 0L,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountSmall.copy(color = color),
        )
    }
}

private const val PREVIEW_YEAR = 2026
private const val PREVIEW_LIMIT = 2_000_000L
private const val PREVIEW_SPENT = 1_700_000L
private const val PREVIEW_ALERT = 80
private const val PREVIEW_PERCENT = 85

private fun previewStatus() =
    BudgetStatus(
        budget =
            Budget(
                "preview",
                null,
                PREVIEW_LIMIT,
                YearMonth.of(PREVIEW_YEAR, Month.NOVEMBER),
                false,
                PREVIEW_ALERT,
                null,
                0,
                0,
            ),
        spent = PREVIEW_SPENT,
        carry = 0,
        available = PREVIEW_LIMIT,
        state = BudgetState.WARNING,
        percent = PREVIEW_PERCENT,
    )

private const val PREVIEW_MARKER = 0.5f

@FinotePreviews
@Composable
private fun BudgetRowPreview() {
    FinotePreviewSurface {
        BudgetRow(status = previewStatus(), title = "Food", onClick = {}, marker = PREVIEW_MARKER)
    }
}
