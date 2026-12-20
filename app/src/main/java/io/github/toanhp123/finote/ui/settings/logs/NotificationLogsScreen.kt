package io.github.toanhp123.finote.ui.settings.logs

import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.finoteRowItems
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatShortDateTime
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.logs.component.LogDetailSheet
import kotlinx.coroutines.launch
import java.time.ZoneId

@Composable
fun NotificationLogsRoute(
    viewModel: NotificationLogsViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val copied = stringResource(R.string.logs_copied)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            NotificationLogsEffect.Close -> {
                onClose()
            }

            NotificationLogsEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(
                            loadError,
                            retryLabel,
                        )
                    ) {
                        viewModel.onIntent(NotificationLogsIntent.RetryClicked)
                    }
                }
            }

            is NotificationLogsEffect.CopySample -> {
                scope.launch {
                    clipboard.setClipEntry(sensitiveClip(effect.json).toClipEntry())
                    snackbarState.show(copied)
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(NotificationLogsIntent.Resumed)
        onPauseOrDispose {}
    }
    NotificationLogsScreen(state, viewModel::onIntent, modifier, contentPadding)
}

@Composable
fun NotificationLogsScreen(
    state: NotificationLogsState,
    onIntent: (NotificationLogsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val isContent = !state.isLoading && !state.hasError && state.logs.isNotEmpty()
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val listState = key(isContent) { rememberLazyListState() }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinoteTopBar(
                title = stringResource(R.string.settings_logs_title),
                onBack = { onIntent(NotificationLogsIntent.BackClicked) },
                isDividerShown = isContent && listState.canScrollBackward,
            )
            when {
                state.isLoading -> {
                    val side = FinoteTheme.spacing.lg
                    FinoteSkeletonList(
                        PaddingValues(start = side, top = contentPadding.calculateTopPadding(), end = side),
                    )
                }

                state.hasError -> {
                    FinoteErrorState(onRetry = { onIntent(NotificationLogsIntent.RetryClicked) })
                }

                state.logs.isEmpty() -> {
                    FinoteEmptyState(iconRes = R.drawable.ic_notifications, title = stringResource(R.string.logs_empty))
                }

                else -> {
                    LogList(state, onIntent, contentPadding, listState = listState)
                }
            }
        }
        LogDetailSheet(state, onIntent)
    }
}

@Composable
private fun LogList(
    state: NotificationLogsState,
    onIntent: (NotificationLogsIntent) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
) {
    // The rows are not in a card, so the row indent puts their titles at the screen margin `lg` (D2).
    val indent = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
    LazyColumn(state = listState, contentPadding = contentPadding) {
        finoteRowItems(
            state.logs,
            hasLeading = false,
            key = { it.id },
            indent = { indent },
            endIndent = indent,
        ) { log ->
            LogRow(log, state.bankNames[log.packageName] ?: log.packageName, indent) {
                onIntent(NotificationLogsIntent.LogClicked(log.id))
            }
        }
    }
}

@Composable
private fun LogRow(
    log: NotificationLog,
    sourceName: String,
    indent: Dp,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val time = remember(log.receivedAt, locale) { formatShortDateTime(log.receivedAt, ZoneId.systemDefault(), locale) }
    val meta = stringResource(R.string.logs_row_meta, time, log.status.name)
    val lines = listOfNotNull(meta, log.failureReason, log.content.takeIf { it.isNotBlank() })
    FinoteListRow(
        title = sourceName,
        subtitle = lines.joinToString("\n"),
        trailing = log.parsed?.let { { MoneyText(amount = it.amount, kind = moneyKindOf(it.type)) } },
        onClick = onClick,
        indent = indent,
        endIndent = indent,
        // Meta, failure reason and one line of content, as before the rows moved to FinoteListRow.
        subtitleMaxLines = 3,
    )
}

private fun moneyKindOf(type: TransactionType) =
    when (type) {
        TransactionType.INCOME, TransactionType.REFUND -> MoneyKind.Income
        TransactionType.EXPENSE -> MoneyKind.Expense
        TransactionType.TRANSFER -> MoneyKind.Transfer
        TransactionType.ADJUSTMENT -> MoneyKind.Neutral
    }

/** A clip the keyboard and the system toast hide: API 33 and up honor the sensitive flag, lower versions ignore it. */
private fun sensitiveClip(text: String): ClipData =
    ClipData.newPlainText("", text).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
    }
