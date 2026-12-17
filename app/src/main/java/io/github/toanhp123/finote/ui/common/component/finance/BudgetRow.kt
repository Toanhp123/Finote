package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.leftOf
import io.github.toanhp123.finote.ui.common.format.overByOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.format.wordOf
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
 * One budget as a row of a card list: it draws no card of its own. The row opens its report; [onEdit] (null in a
 * past month) is a separate button. [leading] is the icon in front of [title]. [marker] (0..1) is where today sits on
 * the bar. It is not a `FinoteListRow` because its small print and bar span under the icon, below the title line.
 */
@Composable
fun BudgetRow(
    status: BudgetStatus,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    marker: Float? = null,
    onEdit: (() -> Unit)? = null,
) {
    val spacing = FinoteTheme.spacing
    // The `md` side padding is drawn by the children, not the column: the edit button's 48dp box takes the row's `md`
    // top and bottom padding as its margin (as `FinoteListRow(isTrailingTouchTarget)` does) and ends at the row edge,
    // so the row is 64dp beside a 40dp icon, not 72dp, and the icon ends `md` from the edge.
    Column(modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f).padding(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                leading?.invoke()
                NameAndState(title = title, status = status, modifier = Modifier.weight(1f))
            }
            if (onEdit != null) {
                FinoteIconButton(
                    iconRes = R.drawable.ic_edit,
                    contentDescription = stringResource(R.string.budget_edit_cd, title),
                    onClick = onEdit,
                )
            }
        }
        // The lines under the name start where the name does.
        val indent = if (leading != null) FinoteTheme.sizes.avatar + spacing.md else spacing.none
        BudgetSmallPrint(
            status = status,
            modifier = Modifier.padding(start = spacing.md + indent, end = spacing.md, bottom = spacing.md),
        ) {
            FinoteProgressBar(fraction = fractionOf(status), tone = toneOf(status.state), marker = marker)
        }
    }
}

@Composable
private fun NameAndState(
    title: String,
    status: BudgetStatus,
    modifier: Modifier = Modifier,
) {
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
            Name(title)
            StateText(status)
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        ) {
            Name(title, Modifier.weight(1f))
            StateText(status, Modifier.limitWidth(STATE_MAX_SHARE))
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

/**
 * The state in words, always in its color: "Left X", "Almost out · Left X", "Over X" or "Used up". Each amount is its
 * own [MoneyText] in a [FlowRow], so a large font wraps the text instead of clipping a number.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StateText(
    status: BudgetStatus,
    modifier: Modifier = Modifier,
) {
    val word = wordOf(status)
    val overBy = overByOf(status)
    val left = leftOf(status)
    val color = stateColor(status.state)
    val gap = Arrangement.spacedBy(FinoteTheme.spacing.xs)
    FlowRow(
        modifier = modifier,
        horizontalArrangement = gap,
        verticalArrangement = gap,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (word != null) StateWord(stringResource(word), color)
        if (overBy != null) MoneyText(amount = overBy, kind = MoneyKind.Neutral, style = amountStyle(color))
        if (word != null && left != null) {
            // A glyph for the eye only: TalkBack reads "Almost out", "Left", the amount.
            StateWord(stringResource(R.string.budget_separator), color, Modifier.clearAndSetSemantics {})
        }
        if (left != null) {
            StateWord(stringResource(R.string.budget_left), color)
            MoneyText(amount = left, kind = MoneyKind.Neutral, style = amountStyle(color))
        }
    }
}

@Composable
private fun StateWord(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(text = text, modifier = modifier, color = color, style = FinoteTheme.typography.rowSubtitle)
}

@Composable
private fun amountStyle(color: Color): TextStyle = FinoteTheme.typography.amountSmall.copy(color = color)

/** The color of the state's words: plain when normal, so only a warning or a breach stands out. */
@Composable
private fun stateColor(state: BudgetState): Color =
    when (state) {
        BudgetState.NORMAL -> FinoteTheme.scheme.onSurface
        BudgetState.WARNING -> FinoteTheme.colors.warning.color
        BudgetState.OVER -> FinoteTheme.scheme.error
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
        BudgetRow(status = previewStatus(), title = "Food", onClick = {}, marker = PREVIEW_MARKER, onEdit = {})
    }
}
