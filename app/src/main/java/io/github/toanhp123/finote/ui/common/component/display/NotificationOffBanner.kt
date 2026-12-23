package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/** Tells the user that some notifications are off; [text] says which. [onEnable] asks again or opens the settings. */
@Composable
fun NotificationOffBanner(
    text: String,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteCard(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.body,
            )
            FinoteButton(
                text = stringResource(R.string.notifications_turn_on),
                onClick = onEnable,
                style = FinoteButtonStyle.Secondary,
            )
        }
    }
}

@FinotePreviews
@Composable
private fun NotificationOffBannerPreview() {
    FinotePreviewSurface { NotificationOffBanner(text = "Budget alerts are off", onEnable = {}) }
}
