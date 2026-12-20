package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

/**
 * Shows [content] for [target] and slides it when [monthOf] gives another month: up for a later month, down for an
 * earlier one. The key is the month, so a new [target] of the same month (or a null month, which sorts first and
 * never slides on its own) swaps in place; the outgoing content keeps its own value.
 */
@Composable
fun <T> MonthSlideContent(
    target: T,
    monthOf: (T) -> YearMonth?,
    modifier: Modifier = Modifier,
    label: String = "monthSlide",
    content: @Composable (T) -> Unit,
) {
    val motion = FinoteTheme.motion
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = monthOf,
        transitionSpec = {
            val direction = if (compareValues(monthOf(targetState), monthOf(initialState)) >= 0) 1 else -1
            (
                slideInVertically(motion.monthSlide) { it * direction } + fadeIn(motion.standard) togetherWith
                    slideOutVertically(motion.monthSlide) { -it * direction } + fadeOut(motion.standard)
            )
        },
        label = label,
    ) { shown -> content(shown) }
}

private const val MILLION = 1_000_000L

@FinotePreviews
@Composable
private fun MonthSlideContentPreview() {
    FinotePreviewSurface {
        MonthSlideContent(target = MILLION, monthOf = { null }) { MoneyText(amount = it, kind = MoneyKind.Neutral) }
    }
}
