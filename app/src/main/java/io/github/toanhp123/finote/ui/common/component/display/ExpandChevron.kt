package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** A chevron that points right when closed and down when open. Its description names the action a tap does. */
@Composable
fun ExpandChevron(
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val degrees by animateFloatAsState(if (isExpanded) EXPANDED_DEGREES else 0f, FinoteTheme.motion.standard)
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = stringResource(if (isExpanded) R.string.action_collapse else R.string.action_expand),
        modifier = modifier.size(FinoteTheme.sizes.iconMd).rotate(degrees),
        tint = FinoteTheme.scheme.onSurfaceVariant,
    )
}

@FinotePreviews
@Composable
private fun ExpandChevronPreview() {
    FinotePreviewSurface {
        Row {
            ExpandChevron(isExpanded = false)
            ExpandChevron(isExpanded = true)
        }
    }
}

private const val EXPANDED_DEGREES = 90f
