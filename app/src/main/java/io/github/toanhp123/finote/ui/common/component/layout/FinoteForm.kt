package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val PREVIEW_GROUPS = 3

/**
 * A full-screen form: [content] scrolls, its children (groups of fields) `xl` apart, and [footer] (Save) is pinned
 * under it and rises with the keyboard. Never put it in a sheet, which already scrolls. It draws `sm` above the first
 * child, and under the last one when there is no [footer].
 *
 * The caller passes `padding.page` as [contentPadding] and does nothing else: the form pads itself with it and
 * consumes its insets, so the footer sits right on the keyboard instead of a nav-bar height above it.
 */
@Composable
fun FinoteForm(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = FinoteTheme.spacing
    // The padding is consumed before imePadding, or the keyboard would count the nav bar twice. The footer sits in
    // the same imePadding column as the scroll, so it rises with the keyboard.
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .imePadding(),
    ) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = spacing.lg,
                        top = spacing.sm,
                        end = spacing.lg,
                        bottom = if (footer == null) spacing.sm else spacing.none,
                    ),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
            content = content,
        )
        footer?.let { Column(Modifier.padding(spacing.lg)) { it() } }
    }
}

@FinotePreviews
@Composable
private fun FinoteFormPreview() {
    FinotePreviewSurface {
        FinoteForm(contentPadding = PaddingValues(), footer = { FinoteButton(text = "Save", onClick = {}) }) {
            repeat(PREVIEW_GROUPS) { Text("Group ${it + 1}", color = FinoteTheme.scheme.onSurface) }
        }
    }
}
