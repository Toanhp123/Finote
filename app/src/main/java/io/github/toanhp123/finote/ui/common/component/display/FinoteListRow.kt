package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A row at least as tall as a touch target. The title wraps, so a large font scale never hides it.
 * The row pads itself `md` on every side, so in a card it spans the card and its ripple reaches the card edge.
 * [indent] moves the content, not the click area; [endIndent] does the same at the end, so a row that breaks out of
 * side padding keeps [trailing] at the same margin as the text. [trailing] keeps its full width next to the title.
 * When that would leave the title narrower than the theme minimum, [trailing] moves to its own line below the title.
 * The subtitle wraps without limit; [subtitleMaxLines] cuts it with an ellipsis.
 * [isTrailingTouchTarget] is for a [trailing] that is a 48dp touch box around a smaller picture (an icon button): the
 * row pads `md` around its text and leading, and the box uses that padding as its margin instead of adding to it, so
 * the row is as tall as one with a 24dp icon and the box keeps its full size.
 * [titleMaxLines] cuts the title the same way. [isTrailingOnTitle] puts trailing content beside the text level with
 * the title, not centered in the row.
 * [isAccentCaption] draws the title as a hint, `caption` in `scheme.primary` instead of `rowTitle`, for a suggestion
 * with actions.
 * With [onLongClick] the row also answers a long press, announced as [onLongClickLabel]. It needs [onClick]: without
 * one the row has no action at all.
 */
@Composable
fun FinoteListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    indent: Dp = FinoteTheme.spacing.none,
    subtitleMaxLines: Int = Int.MAX_VALUE,
    endIndent: Dp = FinoteTheme.spacing.none,
    isTrailingTouchTarget: Boolean = false,
    isAccentCaption: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    titleMaxLines: Int = Int.MAX_VALUE,
    isTrailingOnTitle: Boolean = false,
) {
    val metrics =
        ListRowMetrics(
            gap = FinoteTheme.spacing.md,
            stackGap = FinoteTheme.spacing.xs,
            minTitleWidth = FinoteTheme.sizes.titleMinWidth * LocalDensity.current.fontScale,
            // The row's padding counts toward the touch target, so the inner minimum is what is left.
            minHeight = FinoteTheme.sizes.touchTarget - FinoteTheme.spacing.md * 2,
            // Drawn by the layout, not a modifier, so a touch target in [trailing] can use it as its margin.
            verticalPadding = FinoteTheme.spacing.md,
            isTrailingTouchTarget = isTrailingTouchTarget,
            isTrailingOnTitle = isTrailingOnTitle,
        )
    Layout(
        content = {
            if (leading != null) Box(Modifier.layoutId(ListRowSlot.Leading)) { leading() }
            RowText(
                title,
                subtitle,
                titleMaxLines,
                subtitleMaxLines,
                isAccentCaption,
                Modifier.layoutId(ListRowSlot.Text),
            )
            if (trailing != null) Box(Modifier.layoutId(ListRowSlot.Trailing)) { trailing() }
        },
        modifier =
            modifier
                .fillMaxWidth()
                .press(onClick, onLongClick, onLongClickLabel)
                .padding(
                    start = FinoteTheme.spacing.md + indent,
                    end = FinoteTheme.spacing.md + endIndent,
                ),
        measurePolicy = { measurables, constraints -> measureListRow(measurables, constraints, metrics) },
    )
}

private fun Modifier.press(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?,
): Modifier =
    when {
        onClick == null -> {
            this
        }

        onLongClick != null -> {
            combinedClickable(
                role = Role.Button,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
        }

        else -> {
            clickable(role = Role.Button, onClick = onClick)
        }
    }

@Composable
private fun RowText(
    title: String,
    subtitle: String?,
    titleMaxLines: Int,
    subtitleMaxLines: Int,
    isAccentCaption: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = title,
            color = if (isAccentCaption) FinoteTheme.scheme.primary else FinoteTheme.scheme.onSurface,
            style = if (isAccentCaption) FinoteTheme.typography.caption else FinoteTheme.typography.rowTitle,
            maxLines = titleMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.rowSubtitle,
                maxLines = subtitleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@FinotePreviews
@Composable
private fun FinoteListRowPreview() {
    FinotePreviewSurface {
        Column {
            FinoteListRow(title = "Title only")
            FinoteListRow(title = "Title and subtitle", subtitle = "Subtitle", onClick = {})
        }
    }
}
