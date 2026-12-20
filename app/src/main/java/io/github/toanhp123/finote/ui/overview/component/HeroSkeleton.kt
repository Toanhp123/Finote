package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.OverviewState

/**
 * The hero card of a month with no budget (the "set a budget" action included), drawn invisibly under a skeleton, so
 * the block is as tall as the card that replaces it, whatever its net worth row and font scale.
 */
@Composable
fun HeroSkeleton(
    state: OverviewState,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        OverviewHero(state.copy(hero = null), {}, Modifier.alpha(0f).clearAndSetSemantics {})
        FinoteSkeleton(Modifier.matchParentSize(), FinoteTheme.shapes.xl)
    }
}
