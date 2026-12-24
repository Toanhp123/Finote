package io.github.toanhp123.finote.ui.common.component.finance

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteStatusTag
import io.github.toanhp123.finote.ui.common.component.display.FinoteSwipeRow
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * One transaction: category tile, title and subtitle on the left, amount on the right.
 * It draws no card: [transactionDays] or the caller's list supplies the surface.
 * When the row is too narrow, the amount moves under the title. The title is cut with an ellipsis, never the amount.
 * A [fee] above zero adds a second line under the amount. [isMuted] dims the row, for one left out of reports.
 * The title and the subtitle take one line each, and the amount stays level with the title, so rows look alike.
 * Under the amount goes the [fee], else the [note], drawn as a tag with [isNoteTag].
 * [stateLabel] tells a screen reader what [isMuted] only shows.
 * [onLongClick] gets the row as the source of a context menu, named by [title]. It needs [onClick].
 * With [onSwipe] the row can be swiped away, see [FinoteSwipeRow].
 */
@Composable
fun TransactionRow(
    title: String,
    subtitle: String,
    amount: Long,
    kind: MoneyKind,
    @DrawableRes iconRes: Int,
    colorArgb: Int,
    modifier: Modifier = Modifier,
    fee: Long = 0,
    note: String? = null,
    isNoteTag: Boolean = false,
    isMuted: Boolean = false,
    stateLabel: String? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: ((MenuSource) -> Unit)? = null,
    onSwipe: ((RowSwipe) -> Unit)? = null,
) {
    FinoteSwipeRow(onSwipe = onSwipe) {
        // The screen reader action, the menu source, the alpha and the clicks share the row's one node.
        var node = modifier.then(rowModifier)
        var longClick: (() -> Unit)? = null
        var longClickLabel: String? = null
        if (stateLabel != null) node = node.semantics { stateDescription = stateLabel }
        if (onLongClick != null) {
            val source = rememberMenuSource(title)
            // Outside the alpha, so the lifted copy of a muted row stays muted.
            node = node.menuSource(source)
            longClick = {
                onLongPressed()
                onLongClick(source)
            }
            longClickLabel = stringResource(R.string.menu_open)
        }
        FinoteListRow(
            modifier = if (isMuted) node.alpha(FinoteTheme.colors.mutedAlpha) else node,
            title = title,
            subtitle = subtitle,
            leading = { CategoryIcon(iconRes = iconRes, colorArgb = colorArgb, contentDescription = null) },
            trailing = { RowAmount(amount, kind, fee, note, isNoteTag) },
            onClick = onClick.takeIf { isEnabled },
            onLongClick = longClick.takeIf { isEnabled },
            onLongClickLabel = longClickLabel,
            titleMaxLines = 1,
            subtitleMaxLines = 1,
            isTrailingOnTitle = true,
        )
    }
}

@Composable
private fun RowAmount(
    amount: Long,
    kind: MoneyKind,
    fee: Long,
    note: String?,
    isNoteTag: Boolean,
) {
    Column(horizontalAlignment = Alignment.End) {
        MoneyText(amount = amount, kind = kind, shrinkToFit = true)
        if (fee <= 0) {
            if (note != null && isNoteTag) {
                FinoteStatusTag(note)
            } else if (note != null) {
                Text(
                    text = note,
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                    maxLines = 1,
                )
            }
            return@Column
        }
        // One node for TalkBack: "Fee" and its amount are read together.
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.transaction_row_fee),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
            MoneyText(
                amount = fee,
                kind = MoneyKind.Expense,
                style = FinoteTheme.typography.caption,
                shrinkToFit = true,
            )
        }
    }
}

@FinotePreviews
@Composable
private fun TransactionRowPreview() {
    FinotePreviewSurface {
        FinoteCard(contentPadding = FinoteTheme.spacing.none) {
            TransactionRow(
                title = "Food",
                subtitle = "Cash",
                amount = 45_000,
                kind = MoneyKind.Expense,
                iconRes = R.drawable.ic_restaurant,
                colorArgb = PreviewRedArgb,
            )
            TransactionRow(
                title = "Salary",
                subtitle = "Bank",
                amount = 15_000_000,
                kind = MoneyKind.Income,
                iconRes = R.drawable.ic_work,
                colorArgb = PreviewGreenArgb,
                onClick = {},
            )
        }
    }
}
