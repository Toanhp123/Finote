package io.github.toanhp123.finote.ui.transactions.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.TransactionListIntent
import io.github.toanhp123.finote.ui.transactions.TransactionListState

/**
 * The banners above the first day, and the gap under the chips. D3: the chips are a top control, so the first content
 * sits `xl` under them; the chips already hold `sm` of it. The banners are `md` apart, and `xl` above the first day.
 */
@Composable
fun TransactionBanners(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    val hasBanner = isListenerOff || state.inboxBannerCount > 0 || state.shownDrifts().isNotEmpty()
    Column(
        modifier =
            modifier
                .padding(start = spacing.lg, top = spacing.xl - spacing.sm, end = spacing.lg)
                .then(if (hasBanner) Modifier.padding(bottom = spacing.xl) else Modifier),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (isListenerOff) ListenerOffBanner(onClick = onOpenSetup)
        if (state.inboxBannerCount > 0) {
            FailedInboxBanner(
                count = state.inboxBannerCount,
                onReview = { onIntent(TransactionListIntent.InboxBannerClicked) },
                onClose = { onIntent(TransactionListIntent.InboxBannerClosed) },
            )
        }
        DriftBanners(state, onIntent)
    }
}

@Composable
private fun DriftBanners(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
) {
    val resources = LocalResources.current
    // One banner for the first drift; the rest only count, so many drifting accounts do not push the list away.
    val shown = state.shownDrifts()
    val drift = shown.firstOrNull() ?: return
    val account = state.accountsById.getValue(drift.accountId)
    BalanceDriftBanner(
        accountName = resources.displayName(account.name, account.nameKey),
        onReconcile = { onIntent(TransactionListIntent.ReconcileClicked(drift.accountId)) },
        otherCount = shown.size - 1,
        isCard = account.type == AccountType.CREDIT_CARD,
    )
}

// A drift on a gone account has no name to show.
private fun TransactionListState.shownDrifts() = drifts.filter { it.accountId in accountsById }
