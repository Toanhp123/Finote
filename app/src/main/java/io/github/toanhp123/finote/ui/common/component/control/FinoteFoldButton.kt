package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val DOWN_DEGREES = 90f
private const val UP_DEGREES = 270f

/**
 * Opens the [hiddenCount] folded rows of a list in place, or folds them. It goes under the last row, where they appear,
 * and is centered in the link color, so it does not read as one more row.
 */
@Composable
fun FinoteFoldButton(
    isExpanded: Boolean,
    hiddenCount: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = FinoteTheme.typography.caption
    val degrees by animateFloatAsState(if (isExpanded) UP_DEGREES else DOWN_DEGREES, FinoteTheme.motion.standard)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .heightIn(min = FinoteTheme.sizes.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (isExpanded) {
                    stringResource(R.string.action_collapse)
                } else {
                    pluralStringResource(R.plurals.action_show_more, hiddenCount, hiddenCount)
                },
            color = FinoteTheme.scheme.primary,
            style = style,
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { style.lineHeight.toDp() }).rotate(degrees),
            tint = FinoteTheme.scheme.primary,
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteFoldButtonPreview() {
    FinotePreviewSurface {
        Column {
            FinoteFoldButton(isExpanded = false, hiddenCount = 2, onToggle = {})
            FinoteFoldButton(isExpanded = true, hiddenCount = 2, onToggle = {})
        }
    }
}
