package io.github.toanhp123.finote.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The load-error snackbar of a screen whose ViewModel outlives it, so a LoadFailed can wait for the user's return and
 * be old by then. It is up only while the screen is resumed and [isFailureStanding]. Returns the call for that effect.
 */
@Composable
fun rememberLoadFailedSnackbar(
    snackbarState: FinoteSnackbarState,
    isFailureStanding: StateFlow<Boolean>,
    onRetry: () -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val message = stringResource(R.string.load_error)
    val actionLabel = stringResource(R.string.action_retry)
    val currentOnRetry by rememberUpdatedState(onRetry)
    var showing by remember { mutableStateOf<Job?>(null) }
    LifecycleResumeEffect(snackbarState) {
        onPauseOrDispose { showing?.cancel() }
    }
    return {
        // Not resumed: dropped. The resume restarts the load, and a new failure sends a new effect.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            showing?.cancel()
            showing =
                scope.launch {
                    val snackbar = launch { if (snackbarState.show(message, actionLabel)) currentOnRetry() }
                    // Gone with the failure: a restart or a fresh result took over.
                    isFailureStanding.first { !it }
                    snackbar.cancel()
                }
        }
    }
}
