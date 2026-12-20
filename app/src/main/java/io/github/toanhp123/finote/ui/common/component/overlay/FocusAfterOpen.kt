package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/**
 * Focuses after the overlay's first two frames, so the keyboard does not start in the frame the overlay opens. Call it
 * from a `LaunchedEffect`: cancellation while waiting skips the focus.
 */
suspend fun FocusRequester.requestFocusAfterOpen() {
    repeat(2) { withFrameNanos { } }
    requestFocus()
}
