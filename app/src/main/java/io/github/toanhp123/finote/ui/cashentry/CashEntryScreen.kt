package io.github.toanhp123.finote.ui.cashentry

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.component.AccountList
import io.github.toanhp123.finote.ui.cashentry.component.AdjustmentConfirmDialog
import io.github.toanhp123.finote.ui.cashentry.component.CashEntrySaveButton
import io.github.toanhp123.finote.ui.cashentry.component.DestinationPage
import io.github.toanhp123.finote.ui.cashentry.component.KeypadPage
import io.github.toanhp123.finote.ui.cashentry.component.PickerPage
import io.github.toanhp123.finote.ui.cashentry.component.RefundListPage
import io.github.toanhp123.finote.ui.cashentry.component.RefundPickerPage
import io.github.toanhp123.finote.ui.cashentry.component.RuleOfferPage
import io.github.toanhp123.finote.ui.cashentry.component.TagDraftDialog
import io.github.toanhp123.finote.ui.cashentry.component.TagsPage
import io.github.toanhp123.finote.ui.cashentry.component.TextPage
import io.github.toanhp123.finote.ui.cashentry.component.isSavePinned
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.finance.CategoryList
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.component.overlay.BulkApplyDialog
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteCalendar
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val FALLBACK_HEIGHT_FRACTION = 0.6f

@Composable
fun CashEntryRoute(
    viewModel: CashEntryViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onShowStaleNotice: () -> Unit = {},
    onOpenEditor: (NavKey) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val closePage = {
        keyboard?.hide()
        // In the category mode the page is the whole sheet: leaving it leaves the sheet, with nothing written.
        viewModel.onIntent(if (state.isCategoryMode) CashEntryIntent.Dismissed else CashEntryIntent.PageClosed)
    }
    // The row cannot be edited and the sheet was never shown: leave at once, without the exit animation.
    ObserveEffects(viewModel.effects) {
        when (it) {
            CashEntryEffect.Close -> onClose()
            CashEntryEffect.ShowAlreadyHandled -> onShowStaleNotice()
            is CashEntryEffect.OpenEditor -> onOpenEditor(it.key)
        }
    }
    // Saved as px: the sub-pages keep the height of the keypad page plus its pinned Save, which they do not show.
    var saveHeightPx by rememberSaveable { mutableIntStateOf(0) }
    // The user types or confirms an amount here: it stays readable.
    AmountsAlwaysShown {
        FinoteBottomSheet(
            modifier = modifier,
            // Edit mode stays hidden until the row filled the form, so the create defaults never flash.
            isVisible = state.isVisible && !state.isLoading,
            // On the rule step the row is saved already: a swipe skips the rule.
            onDismiss = {
                val isOnRuleStep = state.ruleOffer != null
                viewModel.onIntent(if (isOnRuleStep) CashEntryIntent.RuleSkipped else CashEntryIntent.Dismissed)
            },
            // A sheet hidden from the first composition also reports "settled hidden"; that is not a close.
            onDismissComplete = { if (!state.isLoading) onClose() },
            footer =
                if (state.isSavePinned) {
                    {
                        CashEntrySaveButton(
                            state = state,
                            onIntent = viewModel::onIntent,
                            modifier = Modifier.onSizeChanged { saveHeightPx = it.height },
                        )
                    }
                } else {
                    null
                },
        ) {
            BackHandler(enabled = state.page != CashEntryPage.KEYPAD, onBack = closePage)
            BackHandler(enabled = state.ruleOffer != null) { viewModel.onIntent(CashEntryIntent.RuleSkipped) }
            CashEntryScreen(
                state = state,
                onIntent = viewModel::onIntent,
                onPageClose = closePage,
                pinnedSaveHeightPx = saveHeightPx,
            )
        }
        AdjustmentConfirmDialog(isVisible = state.pendingConfirmation != null, onIntent = viewModel::onIntent)
        BulkApplyDialog(
            count = state.bulkApplyCount,
            onConfirm = { viewModel.onIntent(CashEntryIntent.BulkApplyConfirmed) },
            onDismiss = { viewModel.onIntent(CashEntryIntent.BulkApplyDismissed) },
        )
        TagDraftDialog(draft = state.tagDraft, onIntent = viewModel::onIntent)
    }
}

/**
 * The content inside the sheet. It has no ViewModel, so previews and screenshot tests can draw it.
 * Every page is as tall as the keypad page, so the sheet keeps its size when the page changes.
 * [pinnedSaveHeightPx] is the height of the Save the sheet pins under the keypad page, once measured.
 */
@Composable
fun CashEntryScreen(
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    onPageClose: () -> Unit,
    modifier: Modifier = Modifier,
    pinnedSaveHeightPx: Int = 0,
) {
    // After a save that changed the category, the rule step replaces the form for good: the row is saved.
    state.ruleOffer?.let { offer ->
        RuleOfferPage(offer = offer, saveError = state.saveError, onIntent = onIntent, modifier = modifier)
        return
    }
    // Saved as px, so the height is known again after a restore, once the keypad page was measured.
    var keypadHeightPx by rememberSaveable { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // Before the keypad is measured (for example a restore on a picker page) use a share of the screen.
    // Save sits in the sheet footer, outside the keypad page: the sub-pages leave room for it. It is 0 until measured.
    // With a footer the sheet draws no bottom padding under the content and `lg` above the footer; with none it draws
    // `lg` under the content. The sub-page covers the difference, so the sheet keeps its height.
    val footerGapPx = with(density) { FinoteTheme.spacing.lg.roundToPx() }
    val pinnedExtraPx = pinnedSaveHeightPx + footerGapPx
    val isMeasured = keypadHeightPx > 0
    val baseHeightPx =
        if (isMeasured) {
            keypadHeightPx
        } else {
            (LocalWindowInfo.current.containerSize.height * FALLBACK_HEIGHT_FRACTION)
                .toInt()
        }
    val roomPx = if (isMeasured) pinnedExtraPx else 0
    val motion = FinoteTheme.motion
    val slidePx = with(density) { motion.pageSlideOffset.roundToPx() }
    AnimatedContent(
        targetState = state.page,
        transitionSpec = {
            // Shared axis X: the old page fades out first, then the new one fades in, so they never overlap.
            val direction = if (targetState == CashEntryPage.KEYPAD) -1 else 1
            val slide = tween<IntOffset>(motion.pageSlideMillis, easing = motion.emphasizedDecelerate)
            val enter =
                slideInHorizontally(slide) { direction * slidePx } +
                    fadeIn(tween(motion.pageFadeInMillis, delayMillis = motion.pageFadeOutMillis))
            val exit =
                slideOutHorizontally(slide) { -direction * slidePx } + fadeOut(tween(motion.pageFadeOutMillis))
            // No size animation: the container is as tall as the tallest page on every frame, so it never lags a frame.
            (enter togetherWith exit).using(null)
        },
        label = "CashEntryPageTransition",
        modifier = modifier,
    ) { page ->
        if (page == CashEntryPage.KEYPAD) {
            KeypadPage(
                state = state,
                onIntent = onIntent,
                modifier = Modifier.onSizeChanged { keypadHeightPx = it.height },
            )
        } else {
            // The footer brings Save back in the first frame of the way back: the leaving page gives its room up then.
            val isLeaving = transition.targetState == EnterExitState.PostExit
            val pageHeight = with(density) { (baseHeightPx + if (isLeaving) 0 else roomPx).toDp() }
            PickerPage(
                title = pageTitle(page, state.refundedTotal),
                onBack = onPageClose,
                modifier = Modifier.height(pageHeight),
            ) {
                PageContent(page = page, state = state, onIntent = onIntent, onPageClose = onPageClose)
            }
        }
    }
}

@Composable
private fun PageContent(
    page: CashEntryPage,
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    onPageClose: () -> Unit,
) {
    // The pick lists escape the sheet's side padding: the rows move in by the difference at both ends.
    val breakout = FinoteTheme.spacing.lg - FinoteTheme.spacing.md
    when (page) {
        CashEntryPage.ACCOUNT -> {
            AccountList(
                accounts = state.accounts,
                selectedId = state.selectedAccountId,
                onPick = { onIntent(CashEntryIntent.AccountPicked(it)) },
                modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg).fillMaxSize(),
                indent = breakout,
                endIndent = breakout,
            )
        }

        CashEntryPage.DESTINATION -> {
            DestinationPage(
                accounts = state.destinationChoices,
                selectedId = state.destinationId,
                onPick = { onIntent(CashEntryIntent.DestinationPicked(it)) },
                modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
                indent = breakout,
                endIndent = breakout,
            )
        }

        CashEntryPage.CATEGORY -> {
            CategoryList(
                categories = state.categories,
                selectedId = state.selectedCategoryIds[state.type],
                onPick = { onIntent(CashEntryIntent.CategoryPicked(it)) },
                modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg).fillMaxSize(),
                indent = breakout,
                endIndent = breakout,
            )
        }

        CashEntryPage.DATE -> {
            FinoteCalendar(
                selected = state.date,
                onPick = { onIntent(CashEntryIntent.DatePicked(it)) },
                modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg),
            )
        }

        CashEntryPage.FEE, CashEntryPage.NOTE -> {
            TextPickerPage(page, state, onIntent, onPageClose)
        }

        CashEntryPage.TAGS -> {
            TagsPage(
                tags = state.tags,
                selectedIds = state.selectedTagIds,
                onToggle = { onIntent(CashEntryIntent.TagToggled(it)) },
                onAdd = { onIntent(CashEntryIntent.NewTagOpened) },
            )
        }

        CashEntryPage.REFUND_PICKER, CashEntryPage.REFUND_LIST -> {
            RefundPageContent(page, state, onIntent, breakout)
        }

        CashEntryPage.KEYPAD -> {
            error("The keypad page is not a picker page")
        }
    }
}

/** The original picker and the "Đã hoàn" list. Both break out of the side padding like the other pick lists. */
@Composable
private fun RefundPageContent(
    page: CashEntryPage,
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    breakout: Dp,
) {
    val modifier = Modifier.escapeSidePadding(FinoteTheme.spacing.lg).fillMaxSize()
    if (page == CashEntryPage.REFUND_PICKER) {
        RefundPickerPage(
            candidates = state.refundCandidates,
            selectedId = state.refundLink?.id,
            isNoneSelected = state.type == TransactionType.REFUND && state.refundLink == null,
            onPick = { onIntent(CashEntryIntent.RefundOriginalPicked(it)) },
            modifier = modifier,
            indent = breakout,
            endIndent = breakout,
        )
    } else {
        RefundListPage(
            refunds = state.linkedRefunds,
            isEnabled = !state.isDirty && !state.isSaving,
            openableAccountIds = state.accounts.mapTo(mutableSetOf()) { it.id },
            onPick = { onIntent(CashEntryIntent.LinkedRefundClicked(it)) },
            modifier = modifier,
            indent = breakout,
            endIndent = breakout,
        )
    }
}

/** The pages with one text field: the fee and the note. */
@Composable
private fun TextPickerPage(
    page: CashEntryPage,
    state: CashEntryState,
    onIntent: (CashEntryIntent) -> Unit,
    onPageClose: () -> Unit,
) {
    if (page == CashEntryPage.FEE) {
        // One digits-only field on the system number keyboard. The ViewModel keeps the digits and the cap.
        TextPage(
            value = if (state.fee > 0) state.fee.toString() else "",
            onValueChange = { onIntent(CashEntryIntent.FeeChanged(it)) },
            label = stringResource(R.string.cash_entry_fee),
            onDone = onPageClose,
            keyboardType = KeyboardType.Number,
        )
    } else {
        // The system keyboard is up here, so the calculator keypad is not shown.
        TextPage(
            value = state.note,
            onValueChange = { onIntent(CashEntryIntent.NoteChanged(it)) },
            label = stringResource(R.string.cash_entry_note),
            onDone = onPageClose,
            maxLength = CashEntryViewModel.MAX_NOTE_LENGTH,
        )
    }
}

@Composable
private fun pageTitle(
    page: CashEntryPage,
    refundedTotal: Long,
): String {
    // The title of the "Đã hoàn" page holds the amount, so it is a sentence with an argument.
    if (page == CashEntryPage.REFUND_LIST) {
        return stringResource(R.string.refund_refunded, moneyString(refundedTotal, MoneyKind.Neutral))
    }
    return stringResource(
        when (page) {
            CashEntryPage.ACCOUNT -> R.string.cash_entry_account
            CashEntryPage.DESTINATION -> R.string.cash_entry_to_account
            CashEntryPage.CATEGORY -> R.string.cash_entry_category
            CashEntryPage.FEE -> R.string.cash_entry_fee
            CashEntryPage.DATE -> R.string.cash_entry_date
            CashEntryPage.NOTE -> R.string.cash_entry_note
            CashEntryPage.TAGS -> R.string.tag_label
            CashEntryPage.REFUND_PICKER -> R.string.refund_for
            CashEntryPage.REFUND_LIST, CashEntryPage.KEYPAD -> error("The page has no fixed title")
        },
    )
}
