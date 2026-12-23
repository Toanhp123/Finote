package io.github.toanhp123.finote.ui.settings.recurring

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.NotificationOffBanner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMonthDay
import io.github.toanhp123.finote.ui.common.notification.areRecurringRemindersEnabled
import io.github.toanhp123.finote.ui.common.notification.rememberEnableNotifications
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurring.component.PeriodAnswerSheet
import io.github.toanhp123.finote.ui.settings.recurring.component.RecurringRow
import io.github.toanhp123.finote.ui.settings.recurring.logic.textRes
import kotlinx.coroutines.launch

/** [onOpenPlan] gets the id of the plan to edit, or null for a new one. */
@Composable
fun RecurringRoute(
    viewModel: RecurringViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenPlan: (String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    var isReminderEnabled by remember { mutableStateOf(areRecurringRemindersEnabled(context)) }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is RecurringEffect.OpenPlan -> {
                onOpenPlan(effect.planId)
            }

            is RecurringEffect.Answered -> {
                scope.launch { snackbarState.show(resources.getString(effect.message.textRes())) }
            }

            RecurringEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(RecurringIntent.RetryClicked)
                }
            }
        }
    }
    // Resume retries a load that failed; the user can flip the notification setting while the app is away.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(RecurringIntent.Resumed)
        isReminderEnabled = areRecurringRemindersEnabled(context)
        onPauseOrDispose {}
    }
    val enableReminders = rememberEnableNotifications { isReminderEnabled = areRecurringRemindersEnabled(context) }
    RecurringScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onClose,
        modifier = modifier,
        isBannerShown = !isReminderEnabled && !state.overview.isEmpty,
        onEnableReminders = enableReminders,
        contentPadding = contentPadding,
    )
}

/** [isBannerShown] shows the reminders-off banner above the list. */
@Composable
fun RecurringScreen(
    state: RecurringState,
    onIntent: (RecurringIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isBannerShown: Boolean = false,
    onEnableReminders: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    val spacing = FinoteTheme.spacing
    val isContent = !state.isLoading && !state.hasError
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val scrollState = key(isContent) { rememberScrollState() }
    val add = { onIntent(RecurringIntent.AddClicked) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinoteTopBar(
                title = stringResource(R.string.recurring_title),
                onBack = onBack,
                isDividerShown = isContent && scrollState.canScrollBackward,
                actions = {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = stringResource(R.string.recurring_add),
                        onClick = add,
                    )
                },
            )
            when {
                state.isLoading -> {
                    val side = spacing.lg
                    FinoteSkeletonList(
                        PaddingValues(start = side, top = contentPadding.calculateTopPadding(), end = side),
                    )
                }

                state.hasError -> {
                    FinoteErrorState(onRetry = { onIntent(RecurringIntent.RetryClicked) })
                }

                state.overview.isEmpty -> {
                    FinoteEmptyState(
                        iconRes = R.drawable.ic_repeat,
                        title = stringResource(R.string.recurring_empty_title),
                        modifier = Modifier.weight(1f).padding(contentPadding),
                        message = stringResource(R.string.recurring_empty_message),
                        action = { FinoteButton(text = stringResource(R.string.recurring_add), onClick = add) },
                    )
                }

                else -> {
                    PlanList(
                        state = state,
                        onIntent = onIntent,
                        scrollState = scrollState,
                        contentPadding = contentPadding,
                        banner = {
                            if (isBannerShown) {
                                NotificationOffBanner(
                                    text = stringResource(R.string.recurring_reminders_off),
                                    onEnable = onEnableReminders,
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        PeriodAnswerSheet(state = state.sheet, onIntent = { onIntent(RecurringIntent.Answer(it)) })
    }
}

/** The three groups; an empty one is not shown. */
@Composable
private fun PlanList(
    state: RecurringState,
    onIntent: (RecurringIntent) -> Unit,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    banner: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    val overview = state.overview
    Column(
        modifier =
            modifier
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        banner()
        if (overview.questions.isNotEmpty()) {
            FinoteSection(title = stringResource(R.string.recurring_section_questions)) {
                FinoteRowList(overview.questions, hasLeading = false) { item ->
                    RecurringRow(
                        name = item.plan.name,
                        amount = item.plan.amount,
                        type = item.plan.type,
                        detail = questionDetail(item),
                        onClick = { onIntent(RecurringIntent.QuestionClicked(item.period.id)) },
                    )
                }
            }
        }
        PlanSection(R.string.recurring_section_upcoming, overview.upcoming, onIntent)
        PlanSection(R.string.recurring_section_paused, overview.paused, onIntent)
    }
}

@Composable
private fun PlanSection(
    titleRes: Int,
    items: List<PlanItem>,
    onIntent: (RecurringIntent) -> Unit,
) {
    if (items.isEmpty()) return
    FinoteSection(title = stringResource(titleRes)) {
        FinoteRowList(items, hasLeading = false) { item ->
            RecurringRow(
                name = item.plan.name,
                amount = item.plan.amount,
                type = item.plan.type,
                detail = planDetail(item),
                onClick = { onIntent(RecurringIntent.PlanClicked(item.plan.id)) },
            )
        }
    }
}

@Composable
private fun questionDetail(item: PeriodItem): String {
    if (item.daysLate == 0) return stringResource(R.string.recurring_due_today)
    val due = formatMonthDay(item.period.dueDate, LocalConfiguration.current.locales[0])
    val late = pluralStringResource(R.plurals.recurring_days_late, item.daysLate, item.daysLate)
    return "${stringResource(R.string.recurring_due_on, due)} · $late"
}

// A paused plan has nothing next: the section heading says why.
@Composable
private fun planDetail(item: PlanItem): String? {
    val bank = item.bankAccount?.let { displayName(it.name, it.nameKey) }.orEmpty()
    val word =
        when (item.state) {
            PlanItemState.WILL_WRITE -> stringResource(R.string.recurring_state_write)
            PlanItemState.WILL_ASK -> stringResource(R.string.recurring_state_ask)
            PlanItemState.WAITING_FOR_BANK -> stringResource(R.string.recurring_state_waiting, bank)
            PlanItemState.ACCOUNT_UNUSABLE -> stringResource(R.string.recurring_state_unusable)
            PlanItemState.PAUSED -> null
        }
    val dueDate = item.dueDate
    if (word == null || dueDate == null) return null
    return "${formatMonthDay(dueDate, LocalConfiguration.current.locales[0])} · $word"
}
