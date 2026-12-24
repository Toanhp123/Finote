package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.util.lerp
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.fitAutoSize
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun rememberFinoteTitleCollapse(): FinoteTitleCollapse =
    rememberSaveable(saver = FinoteTitleCollapse.Saver) { FinoteTitleCollapse() }

/**
 * Tells [collapse] how far [body] can scroll, so a body that barely overflows collapses the title only that far and a
 * body that fits keeps it large. Call it once per body on screen. These three composables live here, not in
 * `FinoteTitleCollapse.kt`, because the design-system rule wants a preview in every file with a public composable.
 *
 * shortcut: during an `AnimatedContent` crossfade both bodies' trackers run and the last writer wins, so a stale
 * +Infinity from the outgoing body can outlive the incoming one; upgrade to a per-body key if that ever shows.
 */
@Composable
fun TrackBodyScroll(
    collapse: FinoteTitleCollapse,
    body: ScrollState,
) {
    TrackOverflow(collapse, body) { body.maxValue.toFloat() }
}

@Composable
fun TrackBodyScroll(
    collapse: FinoteTitleCollapse,
    body: LazyListState,
) {
    TrackOverflow(collapse, body) { body.overflowPx() }
}

/** For a body with no scrolling of its own (loading, empty, error): the title stays large. */
@Composable
fun NoBodyScroll(collapse: FinoteTitleCollapse) {
    LaunchedEffect(collapse) { collapse.bodyOverflowPx = 0f }
}

@Composable
private fun TrackOverflow(
    collapse: FinoteTitleCollapse,
    body: Any,
    overflowPx: () -> Float,
) {
    val currentOverflowPx by rememberUpdatedState(overflowPx)
    LaunchedEffect(collapse, body) {
        // The overflow shrinks as the title collapses; adding the offset back gives a value the collapse cannot move.
        snapshotFlow { currentOverflowPx() }
            .collect { collapse.bodyOverflowPx = (it + collapse.offsetPx).coerceAtLeast(0f) }
    }
}

// Only a list whose items are all laid out can be measured: otherwise it has more to scroll than we know.
private fun LazyListState.overflowPx(): Float {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull { it.index == info.totalItemsCount - 1 }
    return when {
        info.viewportSize == IntSize.Zero -> {
            Float.POSITIVE_INFINITY
        }

        info.totalItemsCount == 0 -> {
            0f
        }

        firstVisibleItemIndex != 0 || last == null -> {
            Float.POSITIVE_INFINITY
        }

        else -> {
            // Not clamped: the caller adds the offset back and clamps once, or a list that now fits stays capped.
            (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).toFloat()
        }
    }
}

/**
 * A title row with a large title below it. One title does both jobs: [collapse] slides it up into the row and shrinks
 * it to the size of a small title, continuously, so a screen reader reads it once at any scroll. The bar is one
 * layout, so the title and the [actions] are measured in the same pass. [pinned] is drawn under it and never scrolls;
 * the divider is under [pinned].
 */
@Composable
fun FinoteLargeTopBar(
    title: String,
    collapse: FinoteTitleCollapse,
    modifier: Modifier = Modifier,
    isDividerShown: Boolean = false,
    pinned: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = FinoteTheme.spacing
    val touchTarget = FinoteTheme.sizes.touchTarget
    val titleLarge = FinoteTheme.typography.material.titleLarge
    val largeTitle = FinoteTheme.typography.largeTitle
    val drawnSize = remember { DrawnFontSize(largeTitle.fontSize) }
    val policy =
        remember(collapse, spacing, touchTarget, titleLarge) {
            largeTopBarPolicy(collapse, drawnSize, spacing, touchTarget, titleLarge)
        }
    Column(modifier = modifier.fillMaxWidth().topBarDivider(isDividerShown)) {
        Layout(
            content = {
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    color = FinoteTheme.scheme.onSurface,
                    style = largeTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = fitAutoSize(largeTitle),
                    onTextLayout = { drawnSize.value = it.layoutInput.style.fontSize },
                )
            },
            modifier = Modifier.fillMaxWidth(),
            measurePolicy = policy,
        )
        pinned()
    }
}

/** The font size auto-size settled on. Plain, not state: measure writes it and placement reads it in the same pass. */
private class DrawnFontSize(
    var value: TextUnit,
)

/**
 * Children: the actions row, then the title. The title is measured once, at the slot between the start inset and the
 * actions, so it never reaches the actions and its text does not change while it scrolls. At fraction `f` it is
 * scaled by `lerp(1, sEnd, f)` from its start-top corner and moves from under the row to the row's center; the bar is
 * as tall as the row plus what is left of the title block.
 */
private fun largeTopBarPolicy(
    collapse: FinoteTitleCollapse,
    drawnSize: DrawnFontSize,
    spacing: FinoteSpacing,
    touchTarget: Dp,
    titleLarge: TextStyle,
): MeasurePolicy =
    MeasurePolicy { measurables, constraints ->
        val actions = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val rowHeight = max(touchTarget.roundToPx(), titleLarge.lineHeight.roundToPx())
        val slotWidth = constraints.maxWidth - 2 * (spacing.xs + spacing.md).roundToPx() - actions.width
        val title = measurables[1].measure(Constraints(maxWidth = slotWidth.coerceAtLeast(0)))
        val blockHeight = title.height + spacing.sm.roundToPx()
        collapse.maxOffsetPx = blockHeight.toFloat()
        val height = (rowHeight + blockHeight - collapse.offsetPx).roundToInt().coerceAtLeast(rowHeight)
        layout(constraints.maxWidth, height) {
            // Collapsed, the title is titleLarge-sized and no taller than the row (auto-size keeps the line height).
            val endScale =
                minOf(1f, titleLarge.fontSize.toPx() / drawnSize.value.toPx(), rowHeight.toFloat() / title.height)
            val fraction = collapse.fraction
            val scale = lerp(1f, endScale, fraction)
            val originX = if (layoutDirection == LayoutDirection.Ltr) 0f else 1f
            actions.placeRelative(
                constraints.maxWidth - spacing.xs.roundToPx() - actions.width,
                (rowHeight - actions.height) / 2,
            )
            // A layer, not a draw-time transform, so the heading's semantic bounds include the scale.
            title.placeRelativeWithLayer(
                (spacing.xs + spacing.md).roundToPx(),
                lerp(rowHeight.toFloat(), (rowHeight - title.height * endScale) / 2, fraction).roundToInt(),
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(originX, 0f)
            }
        }
    }

@FinotePreviews
@Composable
private fun FinoteLargeTopBarPreview() {
    FinotePreviewSurface {
        FinoteLargeTopBar(
            title = "Transactions",
            collapse = rememberFinoteTitleCollapse(),
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_search,
                    contentDescription = "Search",
                    onClick = {},
                )
            },
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteLargeTopBarCollapsedPreview() {
    FinotePreviewSurface {
        FinoteLargeTopBar(
            title = "Transactions",
            collapse = remember { FinoteTitleCollapse(offsetPx = Float.MAX_VALUE) },
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_search,
                    contentDescription = "Search",
                    onClick = {},
                )
            },
        )
    }
}
