package io.github.toanhp123.finote.ui.settings.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateCheck
import io.github.toanhp123.finote.domain.notification.model.RuleUpdateResult
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteSwitchRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.formatShortDateTime
import io.github.toanhp123.finote.ui.common.openListenerSettings
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.capture.component.AdKeywordList
import io.github.toanhp123.finote.ui.settings.logic.BankSummary
import kotlinx.coroutines.launch
import java.time.ZoneId

@Composable
fun NotificationCaptureSettingsRoute(
    viewModel: NotificationCaptureSettingsViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.category_snack_failed)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            NotificationCaptureSettingsEffect.OpenListenerSettings -> {
                openListenerSettings(context)
            }

            NotificationCaptureSettingsEffect.Close -> {
                onClose()
            }

            NotificationCaptureSettingsEffect.ActionFailed -> {
                scope.launch { snackbarState.show(failed) }
            }

            NotificationCaptureSettingsEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) {
                        viewModel.onIntent(NotificationCaptureSettingsIntent.RetryClicked)
                    }
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(NotificationCaptureSettingsIntent.Resumed)
        onPauseOrDispose {}
    }
    NotificationCaptureSettingsScreen(
        state,
        rememberNotificationListenerEnabled(),
        viewModel::onIntent,
        modifier,
        contentPadding,
    )
}

/** [isAccessEnabled] is read in composition, not in the ViewModel, so the first frame already shows the real value. */
@Composable
fun NotificationCaptureSettingsScreen(
    state: NotificationCaptureSettingsState,
    isAccessEnabled: Boolean,
    onIntent: (NotificationCaptureSettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val scrollState = rememberScrollState()
    Column(modifier = modifier.fillMaxSize()) {
        FinoteTopBar(
            title = stringResource(R.string.settings_capture_title),
            onBack = { onIntent(NotificationCaptureSettingsIntent.BackClicked) },
            isDividerShown = scrollState.canScrollBackward,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(contentPadding)
                    .padding(horizontal = FinoteTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
        ) {
            // The access row and the patterns need no storage chain (the switch comes from preferences), so they stay
            // above the skeleton, the error and the banks.
            AccessSection(isAccessEnabled, onIntent)
            PatternsSection(state, onIntent, zone)
            when {
                state.isLoading -> {
                    BanksSkeleton()
                }

                state.hasError -> {
                    FinoteErrorState(onRetry = { onIntent(NotificationCaptureSettingsIntent.RetryClicked) })
                }

                else -> {
                    if (state.banks.isNotEmpty()) BanksSection(state.banks)
                    if (state.adKeywords.isNotEmpty()) {
                        AdKeywordList(
                            keywords = state.adKeywords,
                            banks = state.banks,
                            onDelete = { onIntent(NotificationCaptureSettingsIntent.AdKeywordDeleteClicked(it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessSection(
    isEnabled: Boolean,
    onIntent: (NotificationCaptureSettingsIntent) -> Unit,
) {
    val accessLabel = if (isEnabled) R.string.settings_access_on else R.string.settings_access_off
    FinoteSection(stringResource(R.string.capture_group_access)) {
        FinoteListRow(
            title = stringResource(R.string.capture_access_row),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(accessLabel),
                        color = FinoteTheme.scheme.onSurfaceVariant,
                        style = FinoteTheme.typography.body,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                        tint = FinoteTheme.scheme.onSurfaceVariant,
                    )
                }
            },
            onClick = { onIntent(NotificationCaptureSettingsIntent.AccessClicked) },
        )
    }
}

@Composable
private fun PatternsSection(
    state: NotificationCaptureSettingsState,
    onIntent: (NotificationCaptureSettingsIntent) -> Unit,
    zone: ZoneId,
) {
    FinoteSection(stringResource(R.string.capture_group_patterns)) {
        val spacing = FinoteTheme.spacing
        if (state.isStatusLoaded) {
            FinoteSwitchRow(
                title = stringResource(R.string.capture_auto_update),
                checked = state.isAutoUpdateEnabled,
                onCheckedChange = { onIntent(NotificationCaptureSettingsIntent.AutoUpdateToggled(it)) },
            )
        } else {
            // The row's place until the first value, so the switch does not flicker from off to on.
            FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.switchTrackHeight + spacing.md * 2))
        }
        // Not FinoteCardInset: the row leaves `xs` under its switch box, so the text pads `xs` on top to sit `sm` (D3,
        // elements stacked in a card) under the switch.
        Column(
            modifier = Modifier.padding(start = spacing.md, top = spacing.xs, end = spacing.md, bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.capture_privacy),
                color = FinoteTheme.scheme.onSurfaceVariant,
                style = FinoteTheme.typography.caption,
            )
            // The button gives the spinner and the disabled look while checking; there is no bare spinner.
            FinoteButton(
                text = stringResource(R.string.capture_check_now),
                onClick = { onIntent(NotificationCaptureSettingsIntent.CheckNowClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = FinoteButtonStyle.Ghost,
                isLoading = state.isChecking,
            )
            state.lastCheck?.let { LastCheckLine(it, zone) }
        }
    }
}

@Composable
private fun LastCheckLine(
    check: RuleUpdateCheck,
    zone: ZoneId,
) {
    val locale = LocalConfiguration.current.locales[0]
    val time = remember(check.checkedAt, zone, locale) { formatShortDateTime(check.checkedAt, zone, locale) }
    Text(
        text = stringResource(R.string.capture_last_check, time, resultText(check.result)),
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.caption,
    )
}

@Composable
private fun BanksSection(banks: List<BankSummary>) {
    FinoteSection(stringResource(R.string.capture_group_banks)) {
        FinoteRowList(banks, hasLeading = false) { bank ->
            FinoteListRow(title = bank.bankName, subtitle = bankSubtitle(bank))
        }
    }
}

@Composable
private fun resultText(result: RuleUpdateResult): String =
    when (result) {
        is RuleUpdateResult.Updated -> {
            val count = result.count
            pluralStringResource(R.plurals.capture_result_updated, count, count)
        }

        RuleUpdateResult.UpToDate -> {
            stringResource(R.string.capture_result_up_to_date)
        }

        RuleUpdateResult.Network -> {
            stringResource(R.string.capture_result_network)
        }

        RuleUpdateResult.Invalid -> {
            stringResource(R.string.capture_result_invalid)
        }

        RuleUpdateResult.Error -> {
            stringResource(R.string.capture_result_error)
        }
    }

@Composable
private fun bankSubtitle(bank: BankSummary): String {
    val count = bank.activeRuleCount
    val summary = pluralStringResource(R.plurals.capture_bank_summary, count, count, bank.highestVersion)
    return if (bank.hasUserEdits) "$summary · ${stringResource(R.string.capture_bank_edited)}" else summary
}

/**
 * The place of the banks section while it loads: a block exactly as big as its title, then rows, `sm` apart as the
 * title and its card are, so the first loaded row lands where the first skeleton row was. The title is drawn invisibly
 * under the block, as the hero card is in Overview, because a line of text is shorter than its `lineHeight`.
 */
@Composable
private fun BanksSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        Box {
            Text(
                text = stringResource(R.string.capture_group_banks),
                modifier = Modifier.alpha(0f).clearAndSetSemantics {},
                style = FinoteTheme.typography.sectionLabel,
            )
            FinoteSkeleton(Modifier.matchParentSize())
        }
        FinoteSkeletonList(PaddingValues(), rows = SKELETON_ROWS)
    }
}

// The banks section is the block the skeleton stands in for: rows under a title.
private const val SKELETON_ROWS = 3
