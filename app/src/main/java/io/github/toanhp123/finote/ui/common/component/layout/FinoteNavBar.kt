package io.github.toanhp123.finote.ui.common.component.layout

import androidx.annotation.DrawableRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.fitAutoSize
import io.github.toanhp123.finote.ui.common.component.display.fitMaxLines
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * A fixed bar with one tab per item: a top hairline, a raised fill, and a label under each icon.
 * The fill runs under the system navigation bar. The bar has a minimum height and grows with the font scale.
 */
@Composable
fun FinoteNavBar(
    items: List<FinoteNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FinoteTheme.colors
    Column(modifier.fillMaxWidth().background(colors.raised)) {
        Box(Modifier.fillMaxWidth().height(FinoteTheme.sizes.border).background(colors.hairline))
        // Tabs take the height of the tallest one, so a large label never clips and every tab stays fully tappable.
        Row(Modifier.navigationBarsPadding().height(IntrinsicSize.Min)) {
            items.forEachIndexed { index, item ->
                NavTab(
                    item = item,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

internal const val NAV_PILL_TAG = "navPill"

/** One tab of [FinoteNavBar]. [label] is spoken by a screen reader; [hasBadge] adds a red dot and "new" to it. */
data class FinoteNavItem(
    @DrawableRes val iconRes: Int,
    val label: String,
    val hasBadge: Boolean = false,
)

@Composable
private fun NavTab(
    item: FinoteNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = FinoteTheme.scheme
    val source = remember { MutableInteractionSource() }
    // A badged tab speaks one description ("X, new") instead of its label plus a second one.
    val badgeDescription = if (item.hasBadge) stringResource(R.string.nav_item_new_cd, item.label) else null
    Column(
        // The tab keeps the full-height touch target; the pill below draws the ripple so it matches what is seen.
        modifier =
            modifier
                .fillMaxHeight()
                .heightIn(min = FinoteTheme.sizes.navBarHeight)
                .selectable(
                    selected = selected,
                    interactionSource = source,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ).semantics { badgeDescription?.let { contentDescription = it } }
                .padding(vertical = FinoteTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Top-aligned so the icons line up when labels wrap to different line counts; md above and below fills the
        // minimum height at one line, so the content still looks centered at normal font.
        verticalArrangement = Arrangement.Top,
    ) {
        Box(
            modifier =
                Modifier
                    .testTag(NAV_PILL_TAG)
                    .size(width = FinoteTheme.sizes.navItemWidth, height = FinoteTheme.sizes.navItemHeight)
                    .clip(FinoteTheme.shapes.full)
                    .background(if (selected) scheme.primaryContainer else Color.Transparent)
                    .indication(source, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Box {
                Icon(
                    painter = painterResource(item.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                )
                if (item.hasBadge) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(FinoteTheme.sizes.badgeDot + FinoteTheme.sizes.badgeRing * 2)
                            .background(FinoteTheme.colors.badgeRing, FinoteTheme.shapes.full)
                            .padding(FinoteTheme.sizes.badgeRing)
                            .background(FinoteTheme.colors.badge, FinoteTheme.shapes.full),
                    )
                }
            }
        }
        val style = FinoteTheme.typography.material.labelMedium
        Text(
            text = item.label,
            modifier =
                (if (item.hasBadge) Modifier.clearAndSetSemantics {} else Modifier)
                    .padding(horizontal = FinoteTheme.spacing.xs),
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            style = style,
            textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.SemiBold else null,
            maxLines = fitMaxLines(item.label, 2),
            overflow = TextOverflow.Ellipsis,
            // A one-word label shrinks to fit its tab instead of breaking in the middle.
            autoSize = fitAutoSize(style),
        )
    }
}

/** The five main destinations, for previews and screenshot tests. */
internal fun previewNavItems(hasSettingsBadge: Boolean = false): List<FinoteNavItem> =
    listOf(
        FinoteNavItem(R.drawable.ic_home, "Home"),
        FinoteNavItem(R.drawable.ic_receipt_long, "Activity"),
        FinoteNavItem(R.drawable.ic_bar_chart, "Reports"),
        FinoteNavItem(R.drawable.ic_pie_chart, "Budget"),
        FinoteNavItem(R.drawable.ic_settings, "Settings", hasBadge = hasSettingsBadge),
    )

@FinotePreviews
@Composable
private fun FinoteNavBarPreview() {
    FinotePreviewSurface {
        FinoteNavBar(items = previewNavItems(), selectedIndex = 0, onSelect = {})
        FinoteNavBar(items = previewNavItems(hasSettingsBadge = true), selectedIndex = 4, onSelect = {})
    }
}
