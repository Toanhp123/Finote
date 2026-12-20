package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.ScrollState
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
 * child, and under the last one when there is no [footer]. With a [footer] the scroll pads `xs` under the last child,
 * so a control under 48dp keeps its touch margin there, and the footer pads `lg - xs` over its content: the gap from
 * the last child to the footer is `lg`.
 *
 * The caller passes `padding.page` as [contentPadding] and does nothing else: the form pads itself with it and
 * consumes its insets, so the footer sits right on the keyboard instead of a nav-bar height above it.
 *
 * Pass a hoisted [scrollState] when the screen reads the scroll position (the top bar divider).
 */
@Composable
fun FinoteForm(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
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
                    .verticalScroll(scrollState)
                    .padding(
                        start = spacing.lg,
                        top = spacing.sm,
                        end = spacing.lg,
                        // With a footer, `xs` keeps the touch margin of a control under 48dp that ends the content.
                        bottom = if (footer == null) spacing.sm else spacing.xs,
                    ),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
            content = content,
        )
        // The footer's top is `lg - xs`: with the `xs` under the content, the visible gap is `lg`.
        footer?.let {
            Column(
                Modifier.padding(
                    start = spacing.lg,
                    top = spacing.lg - spacing.xs,
                    end = spacing.lg,
                    bottom = spacing.lg,
                ),
            ) { it() }
        }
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
