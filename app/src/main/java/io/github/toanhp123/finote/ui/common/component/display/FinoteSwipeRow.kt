package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** One swipe of one row. A new swipe makes a new one, so an answer never reaches a later swipe. */
@Stable
class RowSwipe {
    enum class Outcome { PENDING, DELETED, RETURNED }

    var outcome: Outcome by mutableStateOf(Outcome.PENDING)
}

/** What the content of a [FinoteSwipeRow] needs. */
@Stable
interface SwipeRowScope {
    /** False while the row is out: the content takes no input then. */
    val isEnabled: Boolean

    /** Carries the screen reader action. Put it on the row's own node. */
    val rowModifier: Modifier

    /** Call it in the long click: the touch in progress can no longer swipe. */
    fun onLongPressed()
}

/**
 * A row on a card that a swipe from end to start deletes. Only the position decides, never the speed: a lift past
 * `motion.swipeDeleteFraction` of the width calls [onSwipe] once and the row slides out, where it stays unless the
 * [RowSwipe.outcome] says it returned. A null [onSwipe]: the row does not swipe.
 * With [onEdit] the other direction edits, past the same threshold; the row then comes straight back. It counts only
 * beside an [onSwipe].
 */
@Composable
fun FinoteSwipeRow(
    onSwipe: ((RowSwipe) -> Unit)?,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    content: @Composable SwipeRowScope.() -> Unit,
) {
    val row = remember { SwipeRowState() }
    // Read through these, so a list update does not restart the detector and drop a drag.
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val currentOnEdit by rememberUpdatedState(onEdit)
    SideEffect { row.isEditable = onEdit != null }
    val haptics by rememberUpdatedState(LocalHapticFeedback.current)
    val fraction = FinoteTheme.motion.swipeDeleteFraction
    val spec = FinoteTheme.motion.standard
    val isPastThreshold by remember { derivedStateOf { row.isPast(fraction) } }

    val isReturned = row.swipe?.outcome == RowSwipe.Outcome.RETURNED
    val target = if (row.isOut) -row.width.toFloat() else 0f
    LaunchedEffect(row.turn, target, isReturned) {
        // An answered swipe is forgotten: a later word on it cannot take the row out again.
        if (isReturned) row.swipe = null
        if (!row.isDragging) {
            // A finger that claims the row is heard before this effect is cancelled: one more frame must not undo it.
            animate(row.moved, target, animationSpec = spec) { value, _ -> if (!row.isDragging) row.moved = value }
        }
    }

    val detector =
        if (onSwipe == null) {
            Modifier
        } else {
            Modifier
                .onSizeChanged { row.width = it.width }
                .clipToBounds()
                .pointerInput(Unit) {
                    detectRowSwipe(
                        row = row,
                        onMove = { delta ->
                            if (!row.isDeaf) {
                                val wasPast = row.isPast(fraction)
                                row.moved += delta
                                if (!wasPast && row.isPast(fraction)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                }
                            }
                        },
                        onLift = {
                            if (!row.isDeaf && row.isPast(fraction)) {
                                if (row.offset > 0f) currentOnEdit?.invoke() else currentOnSwipe?.let(row::lift)
                            }
                        },
                    )
                }
        }
    val action = if (onSwipe == null) Modifier else Modifier.swipeActions(row, onSwipe, onEdit)

    SwipeRowLayout(
        offset = { row.offset },
        isPastThreshold = isPastThreshold,
        modifier = modifier.then(detector),
        isDeleted = row.swipe?.outcome == RowSwipe.Outcome.DELETED,
    ) {
        SwipeRowContent(isEnabled = !row.isOut, rowModifier = action, row = row).content()
    }
}

/** The swipes as screen reader actions. None while the row is out. */
@Composable
private fun Modifier.swipeActions(
    row: SwipeRowState,
    onSwipe: (RowSwipe) -> Unit,
    onEdit: (() -> Unit)?,
): Modifier {
    val deleteLabel = stringResource(R.string.action_delete)
    val editLabel = stringResource(R.string.action_edit)
    if (row.isOut) return this
    return semantics(mergeDescendants = true) {
        val delete =
            CustomAccessibilityAction(deleteLabel) {
                if (!row.isOut) {
                    row.lift(onSwipe)
                    true
                } else {
                    false
                }
            }
        val edit =
            onEdit?.let {
                CustomAccessibilityAction(editLabel) {
                    it()
                    true
                }
            }
        customActions = listOfNotNull(edit, delete)
    }
}

/**
 * The picture of a [FinoteSwipeRow] with its row at [offset]: below 0 it deletes, above 0 it edits. Screenshots call
 * it: they cannot drag.
 */
@Composable
internal fun SwipeRowLayout(
    offset: () -> Float,
    isPastThreshold: Boolean,
    modifier: Modifier = Modifier,
    isDeleted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isMoved by remember(offset) { derivedStateOf { offset() != 0f } }
    Box(modifier) {
        // A deleted row leaves the plain card: red would say it can still be kept.
        if (isMoved && !isDeleted) {
            val isEdit by remember(offset) { derivedStateOf { offset() > 0f } }
            val colors = FinoteTheme.colors
            val scheme = FinoteTheme.scheme
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        // Color only where the row has left: under it, it shows through and fringes the card's corner.
                        // Within half a pixel of rest that is nowhere: the clip is empty.
                        .drawWithContent {
                            val moved = offset().roundToInt()
                            clipRect(
                                left = if (moved < 0) size.width + moved else 0f,
                                right = if (moved < 0) size.width else moved.toFloat(),
                            ) { this@drawWithContent.drawContent() }
                        }.background(if (isEdit) scheme.primary else colors.expense.color)
                        .padding(horizontal = FinoteTheme.spacing.lg),
                contentAlignment = if (isEdit) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                val strength = if (isPastThreshold) 1f else FinoteTheme.colors.mutedAlpha
                Icon(
                    painter = painterResource(if (isEdit) R.drawable.ic_edit else R.drawable.ic_delete),
                    contentDescription = null,
                    tint = (if (isEdit) scheme.onPrimary else colors.expense.onColor).copy(alpha = strength),
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                )
            }
        }
        // Read in the layout phase, so a drag recomposes nothing.
        Box(Modifier.offset { IntOffset(offset().roundToInt(), 0) }) { content() }
    }
}

/** What one row remembers about its swipe. Never saved: a row composed anew is at rest. */
private class SwipeRowState {
    /** The sum of the finger's moves. Past 0 only an editable row follows, so it stays under the finger. */
    var moved by mutableFloatStateOf(0f)
    var width by mutableIntStateOf(0)
    var swipe by mutableStateOf<RowSwipe?>(null)

    /** Counts the starts and ends of drags, so the row settles even when both fall in one frame. */
    var turn by mutableIntStateOf(0)
    var isEditable by mutableStateOf(false)
    var isDragging = false
    var isLongPressed = false

    val offset get() = if (isEditable) moved else min(moved, 0f)
    val isOut get() = swipe.let { it != null && it.outcome != RowSwipe.Outcome.RETURNED }

    /** True while moves and lifts count for nothing. */
    val isDeaf get() = isLongPressed || isOut

    fun isPast(fraction: Float) = abs(offset) > width * fraction

    fun lift(onSwipe: (RowSwipe) -> Unit) {
        val next = RowSwipe()
        swipe = next
        onSwipe(next)
    }
}

private class SwipeRowContent(
    override val isEnabled: Boolean,
    override val rowModifier: Modifier,
    private val row: SwipeRowState,
) : SwipeRowScope {
    override fun onLongPressed() {
        row.isLongPressed = true
    }
}

/**
 * `detectHorizontalDragGestures` written out: it also forgets a long press at each new touch, leaves a mostly
 * vertical move to the list, and hears of a drag that ends with neither a lift nor a cancel.
 */
private suspend fun PointerInputScope.detectRowSwipe(
    row: SwipeRowState,
    onMove: (Float) -> Unit,
    onLift: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        row.isLongPressed = false
        var overSlop = 0f
        var isRefused = false
        val start =
            awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                // A refusal is final: the list may take the touch next, and the row then moves under the finger,
                // which bends the path seen from here. A second finger has no path from this down.
                val path = change.position - down.position
                isRefused = isRefused || row.isDeaf || change.id != down.id || abs(path.x) <= abs(path.y)
                if (!isRefused) {
                    change.consume()
                    overSlop = over
                }
            } ?: return@awaitEachGesture
        row.moved = row.offset
        row.isDragging = true
        row.turn++
        var isLifted = false
        try {
            onMove(overSlop)
            isLifted =
                horizontalDrag(start.id) {
                    onMove(it.positionChange().x)
                    it.consume()
                }
        } finally {
            // Also when the row loses its swipe in mid-drag, which removes this detector.
            row.isDragging = false
            if (isLifted) onLift()
            row.turn++
        }
    }
}

@FinotePreviews
@Composable
private fun FinoteSwipeRowPreview() {
    FinotePreviewSurface {
        FinoteCard(contentPadding = FinoteTheme.spacing.none) {
            FinoteSwipeRow(onSwipe = {}) {
                FinoteListRow(title = "Food", modifier = rowModifier, subtitle = "Cash", onClick = {})
            }
            val moved = with(LocalDensity.current) { FinoteTheme.sizes.titleMinWidth.toPx() }
            SwipeRowLayout(offset = { -moved }, isPastThreshold = false) {
                FinoteListRow(title = "Coffee", subtitle = "Cash")
            }
        }
    }
}
