package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.composeunstyled.Scrim
import com.composeunstyled.Sheet
import com.composeunstyled.SheetDetent
import com.composeunstyled.UnstyledModalBottomSheet
import com.composeunstyled.rememberModalBottomSheetState
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.display.raisedSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/**
 * An opaque sheet that slides up over a scrim. It closes on a swipe down, a tap outside or Back, and each of them
 * calls [onDismiss]; the caller then sets [isVisible] to false. A hide the caller starts does not call [onDismiss].
 * [onDismissComplete] runs each time the sheet has settled hidden while [isVisible] is false, whoever started the hide,
 * including the first composition with [isVisible] false. It never runs in previews.
 * A [title] is the first line of the scrolled content, so it scrolls away with it; it is not pinned.
 * [titleLeading] is an icon before the title. [titleTrailing] is an icon button at the end of that line: its 48dp box
 * reaches into the side margin, so the picture ends on the margin line.
 * [content] scrolls when it is taller than the screen. [footer] (a Save button) is pinned under it: it stays visible
 * and rises with the keyboard. With a footer the scrolled content keeps only `xs` of bottom padding, which holds the
 * touch margin of a control under 48dp that ends it, and the sheet pads the footer's top `lg - xs`, as `FinoteForm`
 * does, so the two are 16dp apart; a footer adds no top padding of its own.
 */
@Composable
fun FinoteBottomSheet(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    titleLeading: (@Composable () -> Unit)? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    onDismissComplete: () -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = FinoteTheme.spacing
    val typography = FinoteTheme.typography
    ModalSheet(
        isVisible = isVisible,
        onDismiss = onDismiss,
        onDismissComplete = onDismissComplete,
        modifier = modifier,
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
        footer = footer,
    ) {
        title?.let {
            // An icon or a button is taller than the title: equal padding keeps them on one line.
            val top = if (titleLeading == null && titleTrailing == null) spacing.none else spacing.sm
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                titleLeading?.let { it() }
                Text(
                    text = it,
                    // Beside an icon the title reads as the row it came from, and leaves the weight to the content.
                    style = if (titleLeading == null) typography.heading else typography.rowTitle,
                    color = FinoteTheme.scheme.onSurface,
                    modifier = Modifier.weight(1f).padding(top = top, bottom = spacing.sm).semantics { heading() },
                )
                titleTrailing?.let { Box(Modifier.offset(x = spacing.md)) { it() } }
            }
        }
        content()
    }
}

/** The sheet without the side padding, for content that is as wide as a phone screen (see [FinoteDatePicker]). */
@Composable
internal fun ModalSheet(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissComplete: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalInspectionMode.current) {
        if (isVisible) {
            InlineOverlay(Alignment.BottomCenter) {
                SheetSurface(
                    modifier = modifier.statusBarsPadding().padding(top = FinoteTheme.sizes.touchTarget),
                    contentPadding = contentPadding,
                    footer = footer,
                    content = content,
                )
            }
        }
        return
    }
    val state =
        rememberModalBottomSheetState(
            // Always from hidden: a sheet shown from its first composition (a nav entry) still slides in.
            initialDetent = SheetDetent.Hidden,
            animationSpec = FinoteTheme.motion.sheet,
        )
    val currentOnDismissComplete by rememberUpdatedState(onDismissComplete)
    LaunchedEffect(isVisible) {
        if (isVisible) {
            state.animateTo(SheetDetent.FullyExpanded)
            return@LaunchedEffect
        }
        try {
            state.animateTo(SheetDetent.Hidden)
        } catch (_: CancellationException) {
            // The library's own dismiss or a drag interrupted our animation and finishes the hide itself. Only a
            // cancelled effect (shown again, or left the composition) is a real cancel.
            currentCoroutineContext().ensureActive()
        }
        snapshotFlow { state.currentDetent == SheetDetent.Hidden && state.isIdle }.first { it }
        currentOnDismissComplete()
    }
    // The library also calls onDismiss when the caller hides the sheet; only a user dismiss may reach the caller.
    val visible by rememberUpdatedState(isVisible)
    UnstyledModalBottomSheet(
        state = state,
        onDismiss = { if (visible) onDismiss() },
        overlay = {
            // The library starts the scrim's fade only after a swiped sheet has settled, so the dark would
            // outlast the sheet. Tying its alpha to the sheet's position makes it leave with the sheet.
            Scrim(
                modifier =
                    Modifier.graphicsLayer {
                        alpha = state.progress(SheetDetent.Hidden, SheetDetent.FullyExpanded)
                    },
                enter = fadeIn(),
                exit = fadeOut(),
            )
        },
    ) {
        // The gap that keeps the panel off the status bar goes on the Sheet's own modifier: the library puts its
        // tap handler after it, so a tap in the gap falls through to the scrim and dismisses.
        Sheet(modifier = modifier.statusBarsPadding().padding(top = FinoteTheme.sizes.touchTarget)) {
            CountAsOpenOverlay()
            SheetSurface(contentPadding = contentPadding, footer = footer, content = content)
        }
    }
}

@Composable
internal fun SheetSurface(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = FinoteTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .raisedSurface(FinoteTheme.shapes.sheet)
                .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = FinoteTheme.spacing.sm)
                .size(FinoteTheme.sizes.sheetHandleWidth, FinoteTheme.sizes.sheetHandleHeight)
                .clip(FinoteTheme.shapes.full)
                // A hairline is too faint for a control the user grabs.
                .background(FinoteTheme.scheme.outlineVariant),
        )
        // The outer navigationBarsPadding consumed the bar inset, so the keyboard adds only what is above it.
        // The footer sits in the same imePadding column, so it rises with the keyboard; the scroll takes what is left.
        Column(modifier = Modifier.imePadding()) {
            // With a footer the scroll pads `xs` (the touch margin of a control under 48dp that ends the content) and
            // the footer pads `lg - xs`, so the gap is 16dp as in `FinoteForm`.
            val scrolledPadding = if (footer == null) contentPadding else contentPadding.withBottom(spacing.xs)
            Column(
                modifier =
                    Modifier
                        .weight(
                            1f,
                            fill = false,
                        ).verticalScroll(rememberScrollState())
                        .padding(scrolledPadding),
                content = content,
            )
            footer?.let { Box(Modifier.padding(contentPadding).padding(top = spacing.lg - spacing.xs)) { it() } }
        }
    }
}

private fun PaddingValues.withBottom(bottom: Dp): PaddingValues =
    PaddingValues(
        start = calculateStartPadding(LayoutDirection.Ltr),
        top = calculateTopPadding(),
        end = calculateEndPadding(LayoutDirection.Ltr),
        bottom = bottom,
    )

@FinotePreviews
@Composable
private fun FinoteBottomSheetPreview() {
    FinotePreviewSurface {
        FinoteBottomSheet(
            isVisible = true,
            onDismiss = {},
            title = "Sheet",
            footer = { FinoteButton(text = "Save", onClick = {}, modifier = Modifier.fillMaxWidth()) },
        ) {
            Text("Content", color = FinoteTheme.scheme.onSurface)
        }
    }
}
