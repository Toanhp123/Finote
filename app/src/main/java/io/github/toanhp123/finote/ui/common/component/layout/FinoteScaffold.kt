package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A screen frame: [topBar] above [content], and [bottomBar] drawn over the bottom of [content]. The content always
 * fills the frame: when [isBottomBarVisible] flips, the bar fades with the page transition and no screen resizes,
 * so a list scrolled to its end does not jump.
 */
@Composable
fun FinoteScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    isBottomBarVisible: Boolean = bottomBar != null,
    snackbarState: FinoteSnackbarState? = null,
    content: @Composable (ScaffoldPadding) -> Unit,
) {
    val density = LocalDensity.current
    val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Measured, because a large font makes the bar taller. Until then, its least height.
    var barHeightPx by remember { mutableIntStateOf(0) }
    val barHeight =
        if (barHeightPx > 0) with(density) { barHeightPx.toDp() } else FinoteTheme.sizes.navBarHeight + systemBar
    // A gap past the bar, so the last block does not sit flush against it.
    val barGap = FinoteTheme.spacing.lg
    val gap = FinoteTheme.spacing.sm
    val margin = FinoteTheme.spacing.md
    // The card as measured, and an `md` above and below it, so the last row stops `md` short of the card. Nothing
    // while no snackbar shows: the host is empty then and measures 0.
    var snackbarPx by remember { mutableIntStateOf(0) }
    val reserve = if (snackbarPx > 0) with(density) { snackbarPx.toDp() } + margin * 2 else FinoteTheme.spacing.none
    val padding =
        remember(barHeight, barGap, systemBar, gap, reserve) {
            ScaffoldPadding(
                bar = PaddingValues(bottom = barHeight + barGap + reserve),
                page = PaddingValues(bottom = systemBar),
                list = PaddingValues(top = gap, bottom = systemBar + gap + reserve),
            )
        }
    // Where the card rests: above the bar, or above the page's system bar.
    val restBottom = if (bottomBar != null && isBottomBarVisible) barHeight + barGap else systemBar
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(FinoteTheme.colors.background)
                .statusBarsPadding(),
    ) {
        topBar()
        Box(Modifier.weight(1f)) {
            content(padding)
            if (bottomBar != null) {
                FadingBar(
                    isVisible = isBottomBarVisible,
                    modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeightPx = it.height },
                    bar = bottomBar,
                )
            }
            if (snackbarState != null) {
                FinoteSnackbar(
                    host = snackbarState.host,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(margin)
                            // The larger of the keyboard and the rest position: the keyboard covers the bar.
                            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets(bottom = restBottom)))
                            .onSizeChanged { snackbarPx = it.height },
                )
            }
        }
    }
}

// Its own function: inside the Column, AnimatedVisibility would resolve to the ColumnScope overload.
@Composable
private fun FadingBar(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    bar: @Composable () -> Unit,
) {
    val motion = FinoteTheme.motion
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier,
        // The same timing as the page fade-through, so the bar leaves and returns with its tab.
        enter = fadeIn(tween(motion.pageFadeInMillis, delayMillis = motion.pageFadeOutMillis)),
        exit = fadeOut(tween(motion.pageFadeOutMillis)),
    ) { bar() }
}

@FinotePreviews
@Composable
private fun FinoteScaffoldPreview() {
    FinotePreviewSurface {
        FinoteScaffold(
            topBar = { FinoteTopBar(title = "Home") },
            bottomBar = { FinoteNavBar(items = previewNavItems(), selectedIndex = 1, onSelect = {}) },
        ) { padding ->
            Text(text = "Content", modifier = Modifier.padding(padding.bar))
        }
    }
}
