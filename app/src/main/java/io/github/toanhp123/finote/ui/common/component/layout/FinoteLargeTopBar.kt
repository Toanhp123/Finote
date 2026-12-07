package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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
 * A title row with a large title below it. Scrolling [collapse] shrinks the large title away and fades the small
 * one in. Only one of the two is a heading with the text, so a screen reader reads the title once.
 */
@Composable
fun FinoteLargeTopBar(
    title: String,
    collapse: FinoteTitleCollapse,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = FinoteTheme.spacing
    val isCollapsed by remember(collapse) { derivedStateOf { collapse.fraction >= HALF } }
    Column(modifier.fillMaxWidth()) {
        FinoteTopBar(
            title = title,
            titleModifier =
                Modifier
                    .graphicsLayer { alpha = collapse.fraction }
                    .then(if (isCollapsed) Modifier else Modifier.clearAndSetSemantics {}),
            titleMaxLines = 1, // the full title is the large one; two lines of small title would grow the row
            actions = actions,
        )
        Text(
            text = title,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        collapse.maxOffsetPx = placeable.height.toFloat()
                        val height = (placeable.height - collapse.offsetPx).roundToInt().coerceAtLeast(0)
                        layout(placeable.width, height) { placeable.place(0, -collapse.offsetPx.roundToInt()) }
                    }.graphicsLayer { alpha = 1f - collapse.fraction }
                    .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.sm)
                    .then(if (isCollapsed) Modifier.clearAndSetSemantics {} else Modifier.semantics { heading() }),
            color = FinoteTheme.scheme.onSurface,
            style = FinoteTheme.typography.largeTitle,
        )
    }
}

private const val HALF = 0.5f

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
