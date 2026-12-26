package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

data class FinoteMotion(
    val standard: SpringSpec<Float> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
    /**
     * A sheet sliding in or out: softer than [standard], so a tall panel reads as a slide, not a pop. It moves in
     * pixels and ends within one: the default 0.01 runs on for 0.2 s after the sheet has gone, and blocks touches.
     */
    val sheet: SpringSpec<Float> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 1f,
        ),
    val emphasized: SpringSpec<Float> =
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
    /** How much larger the lifted row of a context menu is drawn. */
    val menuLiftScale: Float = 1.03f,
    /** Share of a row's width a swipe must pass before lifting the finger deletes. */
    val swipeDeleteFraction: Float = 0.4f,
    /** [standard] for a size, such as a card that grows. */
    val standardSize: SpringSpec<IntSize> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
            visibilityThreshold = IntSize.VisibilityThreshold,
        ),
    /** Rows that open under a header: grow down and fade in. */
    val expandEnter: EnterTransition =
        expandVertically(
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
            expandFrom = Alignment.Top,
        ) + fadeIn(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)),
    /** Rows that close: faster than [expandEnter], so the list gives way at once. */
    val expandExit: ExitTransition =
        shrinkVertically(
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessHigh,
                    visibilityThreshold = IntSize.VisibilityThreshold,
                ),
            shrinkTowards = Alignment.Top,
        ) + fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)),
    // Material 3 emphasized decelerate: fast start, long soft stop. For tweens, such as a page slide.
    val emphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f),
    /** The main figure of a month card moving to another month: a short slide, fast start, long soft stop. */
    val monthSlide: FiniteAnimationSpec<IntOffset> = tween(durationMillis = 220, easing = emphasizedDecelerate),
    val shimmerMillis: Int = 1200,
    /** Duration of one turn of the loading arc in a button. */
    val loadingSpinMillis: Int = 1000,
    /** Duration of the page slide in a shared-axis transition. */
    val pageSlideMillis: Int = 300,
    /** Duration of the outgoing page's fade; the incoming fade starts after it. */
    val pageFadeOutMillis: Int = 90,
    /** Duration of the incoming page's fade. */
    val pageFadeInMillis: Int = 210,
    /** Horizontal distance a page slides during a shared-axis transition. */
    val pageSlideOffset: Dp = 30.dp,
)
