package io.github.toanhp123.finote.ui.common.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.SkeletonSurface
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.layout.FinoteForm
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteNavBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteNavItem
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.layout.previewNavItems
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.SnackbarCard
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val SKELETON_HALFWAY = 0.5f
private const val EXTRA_ROWS = 6
private const val FORM_GROUPS = 2
private const val COLLAPSED_OFFSET_PX = 10_000f

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteTopBarPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            FinoteTopBar(title = "Transactions")
            FinoteTopBar(
                title = "A very long title that has to be cut with an ellipsis",
                onBack = {},
                actions = {
                    FinoteIconButton(iconRes = R.drawable.ic_settings, contentDescription = "Settings", onClick = {})
                },
            )
        }
    }
}

/** The tab-root title, expanded: a small bar with an action, then the large title. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteLargeTopBarPreview() {
    FinotePreviewSurface {
        FinoteLargeTopBar(
            title = "Transactions",
            collapse = rememberFinoteTitleCollapse(),
            actions = {
                FinoteIconButton(iconRes = R.drawable.ic_search, contentDescription = "Search", onClick = {})
            },
        )
    }
}

/** The tab-root title, fully collapsed: one titleLarge title centred in the row, clear of the action. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteLargeTopBarCollapsedPreview() {
    FinotePreviewSurface {
        FinoteLargeTopBar(
            title = "Transactions",
            // The bar clamps this to its own maximum once measured.
            collapse = remember { FinoteTitleCollapse(offsetPx = COLLAPSED_OFFSET_PX) },
            actions = {
                FinoteIconButton(iconRes = R.drawable.ic_search, contentDescription = "Search", onClick = {})
            },
        )
    }
}

/** The hairline on the bottom edge, shown once the body scrolls under the bar. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteTopBarDividerPreview() {
    FinotePreviewSurface {
        FinoteTopBar(title = "Transactions", onBack = {}, isDividerShown = true)
    }
}

/** The real tab labels at 200%: a one-word label shrinks inside its tab, a two-word one wraps between words. */
@PreviewTest
@Preview(name = "English large font", locale = "en", fontScale = 2f, widthDp = 360)
@Preview(name = "Vietnamese large font", locale = "vi", fontScale = 2f, widthDp = 360)
@Preview(name = "Japanese large font", locale = "ja", fontScale = 2f, widthDp = 360)
@Preview(name = "Chinese large font", locale = "zh-rCN", fontScale = 2f, widthDp = 360)
@Composable
private fun FinoteNavBarTabLabelsLargeFontPreview() {
    val items =
        listOf(
            FinoteNavItem(R.drawable.ic_home, stringResource(R.string.tab_overview)),
            FinoteNavItem(R.drawable.ic_receipt_long, stringResource(R.string.tab_transactions)),
            FinoteNavItem(R.drawable.ic_bar_chart, stringResource(R.string.tab_analysis)),
            FinoteNavItem(R.drawable.ic_pie_chart, stringResource(R.string.tab_budget)),
            FinoteNavItem(R.drawable.ic_settings, stringResource(R.string.tab_settings), hasBadge = true),
        )
    FinotePreviewSurface {
        Column {
            FinoteNavBar(items = items, selectedIndex = 1, onSelect = {})
            FinoteNavBar(items = items, selectedIndex = 4, onSelect = {})
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteNavBarPreview() {
    FinotePreviewSurface {
        Column {
            FinoteNavBar(items = previewNavItems(), selectedIndex = 0, onSelect = {})
            FinoteNavBar(items = previewNavItems(), selectedIndex = 2, onSelect = {})
        }
    }
}

/** The red dot on the Settings tab, unselected and selected (on the primary fill). */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteNavBarBadgePreview() {
    FinotePreviewSurface {
        Column {
            FinoteNavBar(items = previewNavItems(hasSettingsBadge = true), selectedIndex = 0, onSelect = {})
            FinoteNavBar(items = previewNavItems(hasSettingsBadge = true), selectedIndex = 4, onSelect = {})
        }
    }
}

/** The bar over a row: the raised fill must hide the row and keep the icons readable. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteNavBarOverRowPreview() {
    FinotePreviewSurface {
        Box(contentAlignment = Alignment.Center) {
            SampleRow("Lunch", 45_000, MoneyKind.Expense)
            FinoteNavBar(items = previewNavItems(), selectedIndex = 1, onSelect = {})
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSnackbarPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            SnackbarCard(message = "Transaction deleted", actionLabel = "Undo", onAction = {})
            SnackbarCard(message = "Saved", actionLabel = null, onAction = {})
            SnackbarCard(
                message = "Đã xóa Highlands Coffee Nguyễn Huệ, −45.000 ₫",
                actionLabel = "Hoàn tác",
                onAction = {},
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteEmptyStatePreview() {
    FinotePreviewSurface {
        Column {
            FinoteEmptyState(
                iconRes = R.drawable.ic_receipt_long,
                title = "No transactions yet",
                message = "Add one or let Finote read your bank notifications.",
                action = { FinoteButton(text = "Add", onClick = {}, leadingIcon = R.drawable.ic_add) },
                // The state fills the space it is given, so each one gets a height to share the preview.
                modifier = Modifier.height(400.dp),
            )
            FinoteEmptyState(
                iconRes = R.drawable.ic_receipt_long,
                title = "Nothing here",
                modifier = Modifier.height(240.dp),
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSkeletonPreview() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            SkeletonSurface(progress = { 0f }, modifier = Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget))
            SkeletonSurface(
                progress = { SKELETON_HALFWAY },
                modifier = Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget),
            )
            SkeletonSurface(
                progress = { SKELETON_HALFWAY },
                modifier = Modifier.size(FinoteTheme.sizes.avatar),
                shape = FinoteTheme.shapes.full,
            )
        }
    }
}

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun FinoteScreenLightPreview() {
    SampleScreen()
}

@PreviewTest
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinoteScreenDarkPreview() {
    SampleScreen()
}

/** Rows run behind the bar: the solid fill hides them. */
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun FinoteScreenBehindBarPreview() {
    SampleScreen(extraRows = EXTRA_ROWS)
}

/** No bottom bar: the content and the snackbar card sit at the bottom edge, with no 80dp gap. */
@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun FinoteScreenNoBottomBarPreview() {
    FinoteTheme {
        FinoteScaffold(topBar = { FinoteTopBar(title = "Finote") }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding.page).padding(horizontal = FinoteTheme.spacing.lg)) {
                Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                    SampleRow("Food", 45_000, MoneyKind.Expense)
                    SampleRow("Salary", 15_000_000, MoneyKind.Income)
                    SampleRow("Fuel", 120_000, MoneyKind.Expense)
                }
                SnackbarCard(
                    message = "Transaction deleted",
                    actionLabel = "Undo",
                    onAction = {},
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@PreviewTest
@Preview(name = "Light", device = PHONE)
@Composable
private fun FinoteFormLightPreview() {
    SampleForm()
}

@PreviewTest
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FinoteFormDarkPreview() {
    SampleForm()
}

/** At 200% the fields grow and the footer keeps its place under them. */
@PreviewTest
@Preview(name = "Large font", device = PHONE, fontScale = 2f)
@Composable
private fun FinoteFormLargeFontPreview() {
    SampleForm()
}

/** A full-screen form: two groups of two fields, `xl` apart, with Save pinned under them. */
@Composable
private fun SampleForm() {
    FinoteTheme {
        FinoteScaffold(topBar = { FinoteTopBar(title = "New account", onBack = {}) }) { padding ->
            FinoteForm(
                contentPadding = padding.page,
                footer = { FinoteButton(text = "Save", onClick = {}, modifier = Modifier.fillMaxWidth()) },
            ) {
                repeat(FORM_GROUPS) { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
                        FinoteTextField(value = "Name ${group + 1}", onValueChange = {}, label = "Name")
                        FinoteTextField(value = "", onValueChange = {}, label = "Note", placeholder = "Optional")
                    }
                }
            }
        }
    }
}

/** A home screen: top bar, balance card, rows, bottom nav bar. */
@Composable
private fun SampleScreen(extraRows: Int = 0) {
    FinoteTheme {
        FinoteScaffold(
            topBar = { FinoteTopBar(title = "Finote") },
            bottomBar = { FinoteNavBar(items = previewNavItems(), selectedIndex = 0, onSelect = {}) },
        ) { padding ->
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(padding.bar)
                        .padding(horizontal = FinoteTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            ) {
                BalanceHeroCard(label = "Spent", amount = 2_100_000, income = 15_000_000, net = 12_900_000)
                SampleRow("Food", 45_000, MoneyKind.Expense)
                SampleRow("Salary", 15_000_000, MoneyKind.Income)
                SampleRow("Fuel", 120_000, MoneyKind.Expense)
                repeat(extraRows) { SampleRow("Shopping", 80_000L + it, MoneyKind.Expense) }
            }
        }
    }
}

@Composable
private fun SampleRow(
    title: String,
    amount: Long,
    kind: MoneyKind,
) {
    TransactionRow(
        title = title,
        subtitle = "Cash",
        amount = amount,
        kind = kind,
        iconRes = if (kind == MoneyKind.Income) R.drawable.ic_work else R.drawable.ic_restaurant,
        colorArgb = if (kind == MoneyKind.Income) PreviewGreenArgb else PreviewRedArgb,
    )
}
