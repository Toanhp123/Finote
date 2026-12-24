package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import com.composeunstyled.ModalHost
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

internal const val MODAL_HOST_CONTENT_TAG = "finoteModalHostContent"

/** How many overlays are open, so the host can hide what is behind them from TalkBack. */
@Stable
internal class OverlayTracker {
    var openCount by mutableIntStateOf(0)

    /** How blurred the content is, from 0 (sharp) to 1. [FinoteContextMenu] drives it. */
    var menuBlur by mutableFloatStateOf(0f)
}

internal val LocalOverlayTracker = staticCompositionLocalOf<OverlayTracker?> { null }

/**
 * Wrap the screen in this once per window. Every dialog and sheet below it draws in this window instead of opening
 * a new Android window, which costs a slow first frame. While one is open, [content] is hidden from accessibility.
 */
@Composable
fun FinoteModalHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tracker = remember { OverlayTracker() }
    val blurRadius = FinoteTheme.sizes.menuBlur
    // Fills the window: the overlays fill this host, so a host that wraps nothing (the cash entry sheet) would be 0 px.
    ModalHost(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalOverlayTracker provides tracker) {
            // The host draws the overlays as siblings after this box, so they stay visible to TalkBack.
            Box(
                Modifier
                    .testTag(MODAL_HOST_CONTENT_TAG)
                    .graphicsLayer {
                        val radius = tracker.menuBlur * blurRadius.toPx()
                        // Blur starts at API 31; older devices keep the menu's dim alone.
                        renderEffect = if (radius > 0f) BlurEffect(radius, radius).takeIf { it.isSupported() } else null
                    }.semantics { if (tracker.openCount > 0) hideFromAccessibility() },
            ) { content() }
        }
    }
}

/**
 * Counts the caller as an open overlay while it is composed. The library composes an overlay's content until its
 * exit animation ends, so the count drops only then. Does nothing without a [FinoteModalHost].
 */
@Composable
internal fun CountAsOpenOverlay() {
    val tracker = LocalOverlayTracker.current
    DisposableEffect(tracker) {
        tracker?.let { it.openCount++ }
        onDispose { tracker?.let { it.openCount-- } }
    }
}

@FinotePreviews
@Composable
private fun FinoteModalHostPreview() {
    FinotePreviewSurface {
        FinoteModalHost {
            Text("Behind", style = FinoteTheme.typography.material.bodyMedium, color = FinoteTheme.scheme.onSurface)
        }
    }
}
