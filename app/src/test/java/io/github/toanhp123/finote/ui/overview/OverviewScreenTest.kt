package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.HERO_ITEM_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class OverviewScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val month = YearMonth.of(2026, 11)
    private val start = OverviewState(month = month, today = LocalDate.of(2026, 11, 15), bankNames = emptyMap())
    private val emptyOverview =
        start.copy(
            isLoading = false,
            hasTransactions = false,
            netWorth = NetWorthCardUi.Hidden,
            hero = heroOf(report().copy(income = 0, expense = 0, net = 0)),
        )
    private val populated =
        start.copy(
            isLoading = false,
            hasTransactions = true,
            report = report(),
            hero = heroOf(report()),
            netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000),
        )
    private val budgeted = populated.copy(hero = budgetHeroOf(report()))

    private fun show(
        state: OverviewState,
        isListenerOff: Boolean = false,
        onIntent: (OverviewIntent) -> Unit = {},
        onAddTransaction: (TransactionType) -> Unit = {},
        onOpenSetup: () -> Unit = {},
        fontScale: Float = 1f,
    ) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            FinoteTheme {
                OverviewScreen(
                    state = state,
                    onIntent = onIntent,
                    isListenerOff = isListenerOff,
                    onAddTransaction = onAddTransaction,
                    onOpenSetup = onOpenSetup,
                )
            }
        }
    }

    private fun text(id: Int) = context.getString(id)

    private fun spent() = context.getString(R.string.overview_spent_in, "November")

    private fun button(id: Int): SemanticsNodeInteraction = rule.onNode(hasClickAction() and hasText(text(id)))

    @Test
    fun `the eye says what a tap does`() {
        var state by mutableStateOf(start)
        val intents = mutableListOf<OverviewIntent>()
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = { intents += it }) } }

        // Before the first answer too: the eye is part of the top bar.
        rule.onNodeWithContentDescription(text(R.string.amounts_show_cd)).assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.amounts_hide_cd)).assertHasClickAction().performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.AmountsToggled), intents)

        state = populated.copy(isAmountsHidden = true)
        rule.onNodeWithContentDescription(text(R.string.amounts_hide_cd)).assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.amounts_show_cd)).assertIsDisplayed()
    }

    @Test
    fun `before the first answer only the top bar shows`() {
        show(start)

        rule.onNodeWithText(spent()).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.overview_empty)).assertDoesNotExist()
    }

    @Test
    fun `fresh install shows the hero at zero and the empty state`() {
        var zero = ""
        rule.setContent {
            FinoteTheme {
                zero = moneyString(0, MoneyKind.Neutral)
                OverviewScreen(state = emptyOverview, onIntent = {})
            }
        }

        rule.onNodeWithText(spent()).assertIsDisplayed()
        assertTrue(rule.onAllNodesWithText(zero, substring = true).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText(text(R.string.overview_empty)).assertIsDisplayed()
    }

    @Test
    fun `empty overview has no add button of its own, the floating one is the only`() {
        show(emptyOverview)

        rule.onAllNodesWithText(text(R.string.overview_add_expense)).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.overview_turn_on_capture)).assertDoesNotExist()
    }

    @Test
    fun `empty overview keeps turn-on capture when the listener is off`() {
        var openSetupCount = 0
        show(emptyOverview, isListenerOff = true, onOpenSetup = { openSetupCount++ })

        rule.onAllNodesWithText(text(R.string.overview_add_expense)).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.overview_turn_on_capture)).performClick()

        assertEquals(1, openSetupCount)
    }

    // The button is the one way to turn capture on, so the floating button must not sit on it at first sight.
    @Test
    @Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
    fun `the floating button leaves turn-on capture in view on a short phone`() {
        showShortPhoneWithoutCapture(emptyOverview)

        assertCaptureAboveFab()
    }

    @Test
    @Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
    fun `with a late bill, turn-on capture is still in view on a short phone`() {
        showShortPhoneWithoutCapture(emptyOverview.copy(questions = listOf(attentionQuestion())))

        rule.onNodeWithText("Internet").assertIsDisplayed()
        assertCaptureAboveFab()
    }

    private fun showShortPhoneWithoutCapture(state: OverviewState) {
        val withNetWorth = state.copy(netWorth = NetWorthCardUi.Shown(total = 5_000_000, change = 100_000))
        rule.setContent {
            FinoteTheme {
                // The room under the list that the Overview screenshots give it (a tab root gives the nav bar's).
                val room = PaddingValues(bottom = FinoteTheme.spacing.xxl)
                OverviewScreen(state = withNetWorth, onIntent = {}, contentPadding = room, isListenerOff = true)
            }
        }
    }

    private fun assertCaptureAboveFab() {
        val capture = button(R.string.overview_turn_on_capture).getUnclippedBoundsInRoot()
        val fab = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()

        val onePixel = with(rule.density) { 1.toDp() }
        assertTrue("turn-on capture ends above the floating button", capture.bottom <= fab.top + onePixel)
    }

    @Test
    fun `load error shows the shared error text and Retry sends RetryClicked`() {
        val intents = mutableListOf<OverviewIntent>()
        show(start.copy(isLoading = false, hasError = true), onIntent = { intents += it })

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RetryClicked), intents)
    }

    @Test
    fun `first load shows the hero skeleton and three rows, all inside the side margin`() {
        var inset = Dp.Unspecified
        rule.setContent {
            FinoteTheme {
                inset = FinoteTheme.spacing.lg
                OverviewScreen(state = populated.copy(report = null, hero = null, isLoading = true), onIntent = {})
            }
        }

        val skeletons = rule.onAllNodesWithTag(SKELETON_TAG)
        skeletons.assertCountEquals(4)
        repeat(4) { assertEquals(inset.value, skeletons[it].getUnclippedBoundsInRoot().left.value, 0.5f) }
    }

    @Test
    fun `a load after an error shows the skeleton until it answers`() {
        show(start.copy(isLoading = true, hasError = true, hasTransactions = true))

        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(4)
    }

    @Test
    fun `a report without its budget keeps the hero a skeleton`() {
        show(populated.copy(hero = null))

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(1)
        rule.onNodeWithText(spent()).assertDoesNotExist()
        button(R.string.overview_add_expense).assertIsDisplayed()
    }

    @Test
    fun `first load shows a skeleton as tall as a budget hero with bills`() {
        var state by mutableStateOf(budgeted.copy(report = null, hero = null, isLoading = true))
        rule.setContent { FinoteTheme { OverviewScreen(state = state, onIntent = {}) } }
        val canSpend = context.getString(R.string.overview_can_spend_until, "November")
        val billsLine = context.resources.getQuantityString(R.plurals.overview_dues, 1, 1)
        val skeleton = rule.onAllNodesWithTag(SKELETON_TAG)[0].getUnclippedBoundsInRoot().height
        // The sample card that sizes it is not there to be read.
        rule.onNodeWithText(canSpend).assertDoesNotExist()
        rule.onNodeWithText(billsLine).assertDoesNotExist()

        state = budgeted
        rule.waitForIdle()
        rule.onNodeWithText(billsLine).assertIsDisplayed()

        assertEquals(
            rule
                .onNodeWithTag(HERO_ITEM_TAG)
                .getUnclippedBoundsInRoot()
                .height.value,
            skeleton.value,
            1f,
        )
    }

    @Test
    fun `the hero has no button without bills, the net worth row under the accounts is one`() {
        show(populated)

        rule.onNodeWithText(spent()).assertHasNoClickAction()
        button(R.string.net_worth_title).assertHasClickAction()
        rule.onNodeWithText(text(R.string.overview_net_worth_today)).assertDoesNotExist()
    }

    @Test
    @Config(sdk = [37], qualifiers = "w360dp-h2000dp")
    fun `the blocks are hero, attention, recent, accounts, net worth`() {
        val account = testAccount("a").copy(bankPackageName = "com.example.bank")
        val row = tx(TransactionType.EXPENSE, 50_000)
        show(populated.copy(recent = listOf(row), accounts = listOf(account)), isListenerOff = true)

        val tops =
            listOf(
                spent(),
                text(R.string.overview_attention),
                text(R.string.overview_recent),
                text(R.string.settings_accounts_title),
                text(R.string.net_worth_title),
            ).map {
                rule
                    .onNodeWithText(it)
                    .getUnclippedBoundsInRoot()
                    .top.value
            }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    @Config(sdk = [37], qualifiers = "w360dp-h2000dp")
    fun `the accounts follow the empty state`() {
        show(emptyOverview.copy(accounts = listOf(testAccount("a"))))

        val empty = rule.onNodeWithText(text(R.string.overview_empty)).getUnclippedBoundsInRoot()
        val heading = rule.onNodeWithText(text(R.string.settings_accounts_title)).getUnclippedBoundsInRoot()

        assertTrue(heading.top >= empty.bottom)
        rule.onNode(hasClickAction() and hasText("Test account")).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "w360dp-h2000dp")
    fun `a failed account read hides the cards and the recent rows, not the net worth row`() {
        show(populated.copy(recent = listOf(tx(TransactionType.EXPENSE, 50_000)), accounts = null))

        rule.onNodeWithText(text(R.string.overview_recent)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.settings_accounts_title)).assertDoesNotExist()
        button(R.string.net_worth_title).assertIsDisplayed()
    }

    private fun assertFabAddsExpense(state: OverviewState) {
        val types = mutableListOf<TransactionType>()
        show(state, onAddTransaction = { types += it })

        button(R.string.overview_add_expense).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }

    @Test
    fun `the floating button adds an expense before the body is known`() = assertFabAddsExpense(start)

    @Test
    fun `the floating button adds an expense while loading`() =
        assertFabAddsExpense(populated.copy(report = null, hero = null, isLoading = true))

    @Test
    fun `the floating button adds an expense on the empty overview`() = assertFabAddsExpense(emptyOverview)

    @Test
    fun `the floating button adds an expense on a report`() = assertFabAddsExpense(populated)

    @Test
    fun `the floating button adds an expense on the retry screen`() =
        assertFabAddsExpense(start.copy(isLoading = false, hasError = true))

    @Test
    fun `there is no month switcher`() {
        show(populated)

        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.overview_month_next_cd)).assertDoesNotExist()
    }

    @Test
    fun `there is no top bar plus`() {
        show(populated)

        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).assertDoesNotExist()
    }

    @Test
    @Config(sdk = [37], qualifiers = "w360dp-h2000dp")
    fun `the account cards wait for the bank names, the recent rows and net worth do not`() {
        val row = tx(TransactionType.EXPENSE, 50_000)
        show(populated.copy(recent = listOf(row), accounts = listOf(testAccount("a")), bankNames = null))

        rule.onNodeWithText(text(R.string.overview_recent)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.settings_accounts_title)).assertDoesNotExist()
        button(R.string.net_worth_title).assertIsDisplayed()
    }

    @Test
    fun `last row clears the floating button at font 2`() {
        val row = tx(TransactionType.EXPENSE, 50_000)
        show(populated.copy(recent = listOf(row), accounts = listOf(testAccount("a"))), fontScale = 2f)

        // The first scrollable node is the list; the second is the row of account cards.
        repeat(SWIPES) { rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() } }
        val lastRow = button(R.string.net_worth_title).getUnclippedBoundsInRoot()
        val fab = button(R.string.overview_add_expense).getUnclippedBoundsInRoot()

        val onePixel = with(rule.density) { 1.toDp() }
        assertTrue("the last row ends above the button", lastRow.bottom <= fab.top + onePixel)
    }
}

private const val SWIPES = 6

// A total budget with room left and one bill due: the card most users with a budget see.
private fun budgetHeroOf(report: MonthReport): HeroUi {
    val status =
        BudgetStatus(
            testBudget("t", report.month, limit = 12_000_000),
            spent = 8_450_000,
            carry = 0,
            available = 12_000_000,
            state = BudgetState.NORMAL,
            percent = 70,
        )
    val bill = DueBill(testPlan(), listOf(report.month.atDay(20)))
    val budget = BudgetUi.Loaded(total = status, attention = emptyList())
    return HeroUi(report.month, report, budget, MonthDues(report.month, listOf(bill)))
}

private fun heroOf(report: MonthReport) =
    HeroUi(report.month, report, BudgetUi.Loaded(total = null, attention = emptyList()), dues = null)

private fun report() =
    MonthReport(
        month = YearMonth.of(2026, 11),
        income = 15_000_000,
        expense = 8_450_000,
        net = 6_550_000,
        buckets = emptyList(),
        merchants = emptyList(),
        expenseByCategory = emptyMap(),
        pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
        hasFutureRows = false,
    )
