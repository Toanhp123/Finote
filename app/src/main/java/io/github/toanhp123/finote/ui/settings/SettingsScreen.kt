package io.github.toanhp123.finote.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowIcon
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onOpenCapture: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenKeywordRules: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            SettingsEffect.OpenCaptureSettings -> onOpenCapture()
            SettingsEffect.OpenAccountsSettings -> onOpenAccounts()
            SettingsEffect.OpenRecurringSettings -> onOpenRecurring()
            SettingsEffect.OpenCategoriesSettings -> onOpenCategories()
            SettingsEffect.OpenKeywordRulesSettings -> onOpenKeywordRules()
            SettingsEffect.OpenTagsSettings -> onOpenTags()
            SettingsEffect.OpenFailedInbox -> onOpenInbox()
            SettingsEffect.OpenNotificationLogs -> onOpenLogs()
            SettingsEffect.OpenTrashSettings -> onOpenTrash()
        }
    }
    SettingsScreen(state, rememberNotificationListenerEnabled(), viewModel::onIntent, modifier, contentPadding)
}

/** [isAccessEnabled] is read in composition, not in the ViewModel, so the first frame already shows the real value. */
@Composable
fun SettingsScreen(
    state: SettingsState,
    isAccessEnabled: Boolean,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val collapse = rememberFinoteTitleCollapse()
    val listState = rememberLazyListState()
    TrackBodyScroll(collapse, listState)
    Column(modifier = modifier.fillMaxSize().nestedScroll(collapse.connection)) {
        FinoteLargeTopBar(
            title = stringResource(R.string.tab_settings),
            collapse = collapse,
            isDividerShown = listState.canScrollBackward,
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding =
                PaddingValues(
                    start = FinoteTheme.spacing.lg,
                    end = FinoteTheme.spacing.lg,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
        ) {
            item(key = "accounts") {
                SettingsGroup(
                    titleRes = R.string.settings_group_accounts,
                    entries =
                        listOf(
                            SettingsEntry(
                                icon = R.drawable.ic_payments,
                                title = stringResource(R.string.settings_accounts_title),
                                subtitle = stringResource(R.string.settings_accounts_subtitle),
                                onClick = { onIntent(SettingsIntent.AccountsClicked) },
                            ),
                            SettingsEntry(
                                icon = R.drawable.ic_repeat,
                                title = stringResource(R.string.recurring_title),
                                subtitle = stringResource(R.string.settings_recurring_subtitle),
                                onClick = { onIntent(SettingsIntent.RecurringClicked) },
                            ),
                        ),
                )
            }
            item(key = "categories") {
                SettingsGroup(
                    titleRes = R.string.settings_group_categories,
                    entries =
                        listOf(
                            SettingsEntry(
                                icon = R.drawable.ic_category,
                                title = stringResource(R.string.settings_categories_title),
                                subtitle = stringResource(R.string.settings_categories_subtitle),
                                onClick = { onIntent(SettingsIntent.CategoriesClicked) },
                            ),
                            SettingsEntry(
                                icon = R.drawable.ic_label,
                                title = stringResource(R.string.tag_label),
                                subtitle = stringResource(R.string.settings_tags_subtitle),
                                onClick = { onIntent(SettingsIntent.TagsClicked) },
                            ),
                            SettingsEntry(
                                icon = R.drawable.ic_bolt,
                                title = stringResource(R.string.settings_keyword_rules_title),
                                subtitle = stringResource(R.string.settings_keyword_rules_subtitle),
                                onClick = { onIntent(SettingsIntent.KeywordRulesClicked) },
                            ),
                        ),
                )
            }
            item(key = "capture") {
                SettingsGroup(
                    titleRes = R.string.settings_group_capture,
                    entries = captureEntries(state, isAccessEnabled, onIntent),
                )
            }
            item(key = "data") {
                SettingsGroup(
                    titleRes = R.string.settings_group_data,
                    entries =
                        listOf(
                            SettingsEntry(
                                icon = R.drawable.ic_delete,
                                title = stringResource(R.string.trash_title),
                                subtitle = stringResource(R.string.trash_note),
                                onClick = { onIntent(SettingsIntent.TrashClicked) },
                            ),
                        ),
                )
            }
        }
    }
}

/** One row of a settings group: an icon, a title with a subtitle, and a chevron unless [trailing] says otherwise. */
private data class SettingsEntry(
    @DrawableRes val icon: Int,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
    val trailing: @Composable () -> Unit = {
        RowIcon(
            R.drawable.ic_chevron_right,
            FinoteTheme.scheme.onSurfaceVariant,
        )
    },
)

@Composable
private fun captureEntries(
    state: SettingsState,
    isAccessEnabled: Boolean,
    onIntent: (SettingsIntent) -> Unit,
): List<SettingsEntry> {
    val capture =
        SettingsEntry(
            icon = R.drawable.ic_notifications,
            title = stringResource(R.string.settings_capture_title),
            subtitle = captureSubtitle(state.bankCount, isAccessEnabled),
            onClick = { onIntent(SettingsIntent.CaptureClicked) },
        )
    val inbox =
        SettingsEntry(
            icon = R.drawable.ic_inbox,
            title = stringResource(R.string.settings_inbox_title),
            subtitle = inboxSubtitle(state.inboxCount),
            onClick = { onIntent(SettingsIntent.InboxClicked) },
            trailing = { InboxTrailing(state.hasUnseenInbox) },
        )
    val logs =
        SettingsEntry(
            icon = R.drawable.ic_receipt_long,
            title = stringResource(R.string.settings_logs_title),
            subtitle = stringResource(R.string.settings_logs_subtitle),
            onClick = { onIntent(SettingsIntent.LogsClicked) },
        )
    return if (state.isToolsEnabled) listOf(capture, inbox, logs) else listOf(capture, inbox)
}

@Composable
private fun SettingsGroup(
    @StringRes titleRes: Int,
    entries: List<SettingsEntry>,
) {
    FinoteSection(title = stringResource(titleRes)) {
        FinoteRowList(entries) { entry ->
            FinoteListRow(
                title = entry.title,
                subtitle = entry.subtitle,
                leading = { FinoteRowIcon(entry.icon, FinoteTheme.scheme.primary) },
                trailing = entry.trailing,
                onClick = entry.onClick,
            )
        }
    }
}

@Composable
private fun RowIcon(
    @DrawableRes iconRes: Int,
    tint: Color,
) {
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(FinoteTheme.sizes.iconMd),
        tint = tint,
    )
}

/** The red dot says "new" in text for a screen reader; the subtitle already says how many. */
@Composable
private fun InboxTrailing(hasUnseen: Boolean) {
    val newLabel = stringResource(R.string.settings_inbox_new)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
    ) {
        if (hasUnseen) {
            Box(
                Modifier
                    .size(FinoteTheme.sizes.badgeDot + FinoteTheme.sizes.badgeRing * 2)
                    .background(FinoteTheme.colors.badgeRing, FinoteTheme.shapes.full)
                    .padding(FinoteTheme.sizes.badgeRing)
                    .background(FinoteTheme.colors.badge, FinoteTheme.shapes.full)
                    .semantics { contentDescription = newLabel },
            )
        }
        RowIcon(R.drawable.ic_chevron_right, FinoteTheme.scheme.onSurfaceVariant)
    }
}

@Composable
private fun inboxSubtitle(count: Int): String =
    if (count == 0) {
        stringResource(R.string.settings_inbox_subtitle_empty)
    } else {
        pluralStringResource(R.plurals.settings_inbox_subtitle, count, count)
    }

@Composable
private fun captureSubtitle(
    bankCount: Int,
    isAccessEnabled: Boolean,
): String {
    val access = if (isAccessEnabled) R.string.settings_access_on else R.string.settings_access_off
    return pluralStringResource(
        R.plurals.settings_capture_subtitle,
        bankCount,
        stringResource(access),
        bankCount,
    )
}
