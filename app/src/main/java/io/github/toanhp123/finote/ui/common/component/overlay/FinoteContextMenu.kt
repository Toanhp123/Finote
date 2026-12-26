package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.round
import com.composeunstyled.DialogPanel
import com.composeunstyled.Scrim
import com.composeunstyled.UnstyledDialog
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteListDivider
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.raisedSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

internal const val MENU_LIFTED_ROW_TAG = "finoteMenuLiftedRow"

/** One action of a [FinoteContextMenu]. A destructive one is red, with a divider above it unless it is first. */
data class FinoteMenuItem(
    @DrawableRes val iconRes: Int,
    val label: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
)

/**
 * A menu beside what was pressed: the page dims and, for a liftable [source], blurs behind a copy of the source.
 * A tap outside, Back or the source leaving calls [onDismiss]; the caller then sets [isVisible] to false. An item
 * calls only its own `onClick`, which closes the menu the same way. Without a [source] nothing is drawn.
 * Put it under a [FinoteModalHost], which draws the blur.
 */
@Composable
fun FinoteContextMenu(
    isVisible: Boolean,
    source: MenuSource?,
    items: List<FinoteMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (source == null) return
    if (LocalInspectionMode.current) {
        if (isVisible) {
            InlineOverlay(Alignment.TopStart) {
                MenuLayout(source, progress = { 1f }, modifier = modifier) { MenuCard(items, onClick = {}) }
            }
        }
        return
    }
    MenuDialog(isVisible, source, items, onDismiss, modifier)
}

@Composable
private fun MenuDialog(
    isVisible: Boolean,
    source: MenuSource,
    items: List<FinoteMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val isAttached = source.isAttached
    LaunchedEffect(isVisible, source, isAttached) {
        when {
            !isVisible -> {
                shown = false
            }

            !isAttached -> {
                currentOnDismiss()
            }

            else -> {
                // Before the modal registers: the host saves the focused child then and would focus it again.
                keyboard?.hide()
                focusManager.clearFocus()
                shown = true
            }
        }
    }
    UnstyledDialog(
        visible = shown,
        onDismissRequest = { if (isVisible) onDismiss() },
        overlay = { Scrim(enter = fadeIn(), exit = fadeOut(FinoteTheme.motion.standard)) },
    ) {
        CountAsOpenOverlay()
        // As in FinoteDialog: predictive back is not a key event, and the exit must not let it through.
        BackHandler { if (isVisible) onDismiss() }
        val progress = rememberMenuProgress(isVisible, source)
        val motion = FinoteTheme.motion
        MenuLayout(source, progress = { progress.value }, modifier = modifier) {
            DialogPanel(paneTitle = source.label, enter = fadeIn(motion.emphasized), exit = fadeOut(motion.standard)) {
                // A second tap during the exit runs nothing.
                MenuCard(items, onClick = { if (isVisible) it.onClick() })
            }
        }
    }
}

// One value drives the page blur, the row's lift and the menu's growth, so the three come and go together.
@Composable
private fun rememberMenuProgress(
    isVisible: Boolean,
    source: MenuSource,
): Animatable<Float, *> {
    val tracker = LocalOverlayTracker.current
    // It leaves faster than it comes: the page takes no touch until the exit ends.
    val spec = if (isVisible) FinoteTheme.motion.emphasized else FinoteTheme.motion.standard
    val progress = remember { Animatable(0f) }
    // The app must never stay blurred, however the menu goes away.
    DisposableEffect(tracker) {
        onDispose { tracker?.menuBlur = 0f }
    }
    DisposableEffect(source) {
        source.isLifted = source.isLiftable
        onDispose { source.isLifted = false }
    }
    LaunchedEffect(isVisible, source) {
        progress.animateTo(if (isVisible) 1f else 0f, spec) {
            tracker?.menuBlur = if (source.isLiftable) value.coerceIn(0f, 1f) else 0f
        }
    }
    return progress
}

// The menu's place depends on its own height and on where the source is now, so this is a layout.
@Composable
private fun MenuLayout(
    source: MenuSource,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    menu: @Composable () -> Unit,
) {
    val spacing = FinoteTheme.spacing
    val sizes = FinoteTheme.sizes
    val systemBars = WindowInsets.systemBars
    Layout(
        content = {
            // The row first, so the menu draws over it.
            Box(propagateMinConstraints = true) { if (source.isLiftable) LiftedRow(source, progress) }
            Box(propagateMinConstraints = true) { menu() }
        },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val bounds = source.bounds
        val top = systemBars.getTop(this)
        val bottom = constraints.maxHeight - systemBars.getBottom(this)
        // The menu stays `lg` inside the side bars: landscape with button navigation has one.
        val margin = spacing.lg.roundToPx()
        val minLeft = systemBars.getLeft(this, layoutDirection) + margin
        val maxRight = constraints.maxWidth - systemBars.getRight(this, layoutDirection) - margin
        val menuWidth =
            sizes.menuWidth
                .roundToPx()
                .coerceAtMost(maxRight - minLeft)
                .coerceAtLeast(0)
        val row = measurables[0].measure(Constraints.fixed(bounds.width, bounds.height))
        val card =
            measurables[1].measure(
                Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = (bottom - top).coerceAtLeast(0)),
            )
        layout(constraints.maxWidth, constraints.maxHeight) {
            // The host fills the window (FinoteModalHost), so its insets and edges are the window's.
            val origin = coordinates?.positionInWindow()?.round() ?: IntOffset.Zero
            val placement =
                placeMenu(bounds.top - origin.y, bounds.height, card.height, top, bottom, spacing.sm.roundToPx())
            val isRtl = layoutDirection == LayoutDirection.Rtl
            val start = if (isRtl) bounds.right - menuWidth - origin.x else bounds.left - origin.x
            val left = start.coerceAtMost(maxRight - menuWidth).coerceAtLeast(minLeft)
            // A row that has to move slides from its own place and back to it.
            val rise = bounds.top - origin.y - placement.rowTop
            row.placeWithLayer(bounds.left - origin.x, placement.rowTop) { translationY = rise * (1f - progress()) }
            // It grows from the corner next to the source: a menu pushed off its start edge grows from that side.
            val originX =
                when {
                    left < start -> 1f
                    left > start -> 0f
                    else -> if (isRtl) 1f else 0f
                }
            card.placeWithLayer(left, placement.menuTop) {
                transformOrigin = TransformOrigin(originX, if (placement.isAbove) 1f else 0f)
                scaleX = progress()
                scaleY = progress()
            }
        }
    }
}

// The source's own drawing on a card of its own. It has no semantics and takes no touch.
@Composable
private fun LiftedRow(
    source: MenuSource,
    progress: () -> Float,
) {
    val liftScale = FinoteTheme.motion.menuLiftScale
    val cardColor = FinoteTheme.colors.card
    Box(
        Modifier
            .testTag(MENU_LIFTED_ROW_TAG)
            .graphicsLayer {
                val scale = 1f + (liftScale - 1f) * progress()
                scaleX = scale
                scaleY = scale
            }.clip(FinoteTheme.shapes.lg)
            .drawBehind {
                // The card goes with the drawing: a source that left must not leave an empty one.
                if (source.isAttached && !source.layer.isReleased) {
                    drawRect(cardColor)
                    drawLayer(source.layer)
                }
            },
    )
}

@Composable
private fun MenuCard(
    items: List<FinoteMenuItem>,
    onClick: (FinoteMenuItem) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .raisedSurface(FinoteTheme.shapes.lg)
            .verticalScroll(rememberScrollState())
            .padding(vertical = FinoteTheme.spacing.xs),
    ) {
        items.forEachIndexed { index, item ->
            if (item.isDestructive && index > 0) FinoteListDivider(hasLeading = false)
            MenuRow(item, onClick = { onClick(item) })
        }
    }
}

@Composable
private fun MenuRow(
    item: FinoteMenuItem,
    onClick: () -> Unit,
) {
    val color = if (item.isDestructive) FinoteTheme.colors.expense.color else FinoteTheme.scheme.onSurface
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .padding(horizontal = FinoteTheme.spacing.md, vertical = FinoteTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(item.iconRes),
            contentDescription = null,
            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
            tint = color,
        )
        Text(text = item.label, style = FinoteTheme.typography.rowTitle, color = color)
    }
}

@FinotePreviews
@Composable
private fun FinoteContextMenuPreview() {
    FinotePreviewSurface {
        val source = rememberMenuSource(label = "Food")
        Box(Modifier.fillMaxSize()) {
            FinoteListRow(title = "Food", subtitle = "Cash", modifier = Modifier.menuSource(source))
        }
        FinoteContextMenu(
            isVisible = true,
            source = source,
            items =
                listOf(
                    FinoteMenuItem(R.drawable.ic_edit, "Edit", onClick = {}),
                    FinoteMenuItem(R.drawable.ic_delete, "Delete", onClick = {}, isDestructive = true),
                ),
            onDismiss = {},
        )
    }
}
