package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
