package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews

/**
 * The state of a screen whose load failed: a message and a Retry button that calls [onRetry].
 * It is placed as [FinoteEmptyState] is: centered in the space it is given.
 */
@Composable
fun FinoteErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteEmptyState(
        iconRes = R.drawable.ic_error,
        title = stringResource(R.string.load_error),
        modifier = modifier,
        action = { FinoteButton(text = stringResource(R.string.action_retry), onClick = onRetry) },
    )
}

@FinotePreviews
@Composable
private fun FinoteErrorStatePreview() {
    FinotePreviewSurface { FinoteErrorState(onRetry = {}) }
}
