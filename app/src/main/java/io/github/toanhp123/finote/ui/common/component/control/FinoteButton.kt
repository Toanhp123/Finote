package io.github.toanhp123.finote.ui.common.component.control

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A button at least as tall as a touch target. While [isLoading] it shows a spinner in place of the text,
 * keeps its size, and ignores clicks.
 */
@Composable
fun FinoteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: FinoteButtonStyle = FinoteButtonStyle.Primary,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    @DrawableRes leadingIcon: Int? = null,
) {
    val fade = if (enabled) 1f else FinoteTheme.colors.disabledAlpha
    val palette = style.palette()
    val loadingDescription = stringResource(R.string.cd_loading)
    Box(
        modifier =
            modifier
                .alpha(fade)
                .heightIn(min = FinoteTheme.sizes.touchTarget)
                .clip(FinoteTheme.shapes.md)
                .background(palette.container)
                .border(FinoteTheme.sizes.border, palette.border, FinoteTheme.shapes.md)
                .clickable(
                    enabled = enabled && !isLoading,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { if (isLoading) contentDescription = loadingDescription }
                .padding(horizontal = FinoteTheme.spacing.lg, vertical = FinoteTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        ButtonLabel(
            text = text,
            leadingIcon = leadingIcon,
            color = palette.content,
            modifier = if (isLoading) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier,
        )
        if (isLoading) {
            LoadingArc(color = palette.content)
        }
    }
}

/** A spinning three-quarter arc. Unlike the indeterminate indicator, it shows an arc on its first frame. */
@Composable
private fun LoadingArc(color: Color) {
    val turn by rememberInfiniteTransition(label = "loadingArc").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                tween(durationMillis = FinoteTheme.motion.loadingSpinMillis, easing = LinearEasing),
            ),
        label = "loadingArcTurn",
    )
    CircularProgressIndicator(
        progress = { 0.75f },
        modifier =
            Modifier
                .size(FinoteTheme.sizes.iconSm)
                .graphicsLayer { rotationZ = turn }
                // The button already says "loading"; a bare 75% would be read next to it.
                .clearAndSetSemantics {},
        color = color,
        strokeWidth = FinoteTheme.sizes.progressStroke,
        trackColor = Color.Transparent,
    )
}

/** Look of a [FinoteButton]: one filled main action, a bordered one, a plain one and a destructive one. */
enum class FinoteButtonStyle { Primary, Secondary, Ghost, Danger }

@Composable
private fun ButtonLabel(
    text: String,
    @DrawableRes leadingIcon: Int?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                painter = painterResource(leadingIcon),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconSm),
                tint = color,
            )
        }
        Text(
            text = text,
            color = color,
            style =
                FinoteTheme.typography.material.labelLarge
                    .copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )
    }
}

private class ButtonPalette(
    val container: Color,
    val content: Color,
    val border: Color,
)

@Composable
@ReadOnlyComposable
private fun FinoteButtonStyle.palette(): ButtonPalette {
    val scheme = FinoteTheme.scheme
    val colors = FinoteTheme.colors
    return when (this) {
        FinoteButtonStyle.Primary -> ButtonPalette(scheme.primary, scheme.onPrimary, Color.Transparent)
        FinoteButtonStyle.Secondary -> ButtonPalette(colors.card, scheme.onSurface, colors.glass.stroke)
        FinoteButtonStyle.Ghost -> ButtonPalette(Color.Transparent, scheme.primary, Color.Transparent)
        FinoteButtonStyle.Danger -> ButtonPalette(colors.expense.color, colors.expense.onColor, Color.Transparent)
    }
}

@FinotePreviews
@Composable
private fun FinoteButtonPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteButtonStyle.entries.forEach { style ->
                FinoteButton(
                    text = style.name,
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    style = style,
                    leadingIcon = R.drawable.ic_add,
                )
            }
            FinoteButton(text = "Disabled", onClick = {}, modifier = Modifier.fillMaxWidth(), enabled = false)
            FinoteButton(text = "Loading", onClick = {}, modifier = Modifier.fillMaxWidth(), isLoading = true)
        }
    }
}
