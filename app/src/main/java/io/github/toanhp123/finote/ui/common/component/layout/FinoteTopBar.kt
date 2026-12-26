package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.dropUnlessResumed
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A title row. A back button shows when [onBack] is set. [actions] sit at the end. The title wraps up to two lines.
 * [pinned] is drawn under the row and never scrolls: a control that stays above the body, such as tabs.
 * [isDividerShown] fades in a hairline on the bottom edge, under [pinned]; it takes no height.
 */
@Composable
fun FinoteTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    isDividerShown: Boolean = false,
    pinned: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = FinoteTheme.spacing
    Column(modifier = modifier.fillMaxWidth().topBarDivider(isDividerShown)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = FinoteTheme.sizes.touchTarget)
                    .padding(horizontal = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                FinoteIconButton(
                    iconRes = R.drawable.ic_arrow_back,
                    contentDescription = stringResource(R.string.cd_back),
                    // A page still fading in or out is below RESUMED; a tap on it then would leave a second time.
                    onClick = dropUnlessResumed { onBack() },
                )
            }
            Text(
                text = title,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = if (onBack == null) spacing.md else spacing.xs)
                        .semantics { heading() },
                color = FinoteTheme.scheme.onSurface,
                style = FinoteTheme.typography.material.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
        pinned()
    }
}

@FinotePreviews
@Composable
private fun FinoteTopBarPreview() {
    FinotePreviewSurface {
        FinoteTopBar(
            title = "Transactions",
            onBack = {},
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_settings,
                    contentDescription = "Settings",
                    onClick = {},
                )
            },
        )
    }
}

@FinotePreviews
@Composable
private fun FinoteTopBarDividerPreview() {
    FinotePreviewSurface {
        FinoteTopBar(title = "Transactions", onBack = {}, isDividerShown = true)
    }
}
