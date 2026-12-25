package io.github.toanhp123.finote.ui.overview

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

private val NOVEMBER = YearMonth.of(2026, 11)
private const val MILLION = 1_000_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class OverviewBlocksScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intents = mutableListOf<OverviewIntent>()
    private val bank = testAccount(id = "a1", name = "Alpha bank")
    private val row =
        Transaction(
            id = "t1",
            amount = 50_000,
            feeAmount = 0,
            type = TransactionType.EXPENSE,
            adjustmentDirection = null,
            accountId = "a1",
            toAccountId = null,
            timestamp = 0,
            deletedAt = null,
            createdAt = 0,
            updatedAt = 0,
        )
    private val base =
        OverviewState(
            isLoading = false,
            month = NOVEMBER,
            today = LocalDate.of(2026, 11, 15),
            hasTransactions = true,
            report = report(),
            hero = HeroUi(NOVEMBER, report(), BudgetUi.Loaded(total = null, attention = emptyList()), dues = null),
            netWorth = NetWorthCardUi.Hidden,
            accounts = listOf(bank),
        )

    private fun report() =
        MonthReport(
            month = NOVEMBER,
            income = 12 * MILLION,
            expense = 5 * MILLION,
            net = 7 * MILLION,
            buckets = emptyList(),
            merchants = emptyList(),
            expenseByCategory = emptyMap(),
            pace = Pace(percent = null, thisMonth = emptyList(), lastMonth = emptyList()),
            hasFutureRows = false,
        )

    private fun show(
        state: OverviewState,
        rowActions: TransactionRowActions = TransactionRowActions(),
    ) = rule.setContent {
        FinoteTheme { OverviewScreen(state = state, onIntent = { intents += it }, rowActions = rowActions) }
    }

    private fun text(id: Int) = context.getString(id)

    // The list is lazy: bring the block under test into the window first.
    private fun scrollTo(label: String) {
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(label))
    }

    // On to the end of the list, so the row is clear of the floating button, which would take the touch.
    private fun scrollToRecentRow() {
        scrollTo(text(R.string.transactions_uncategorized))
        rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
    }

    @Test
    fun `recent rows show and open by id`() {
        show(base.copy(recent = listOf(row)))

        scrollToRecentRow()
        rule.onNodeWithText(text(R.string.overview_recent)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.transactions_uncategorized)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RecentClicked("t1")), intents)
    }

    @Test
    fun `a long press on a recent row reports it`() {
        val pressed = mutableListOf<String>()
        show(base.copy(recent = listOf(row)), TransactionRowActions(onOpenMenu = { id, _ -> pressed += id }))

        scrollToRecentRow()
        rule.onNodeWithText(text(R.string.transactions_uncategorized)).performTouchInput { longClick() }

        assertEquals(listOf("t1"), pressed)
    }

    @Test
    fun `a recent row of an archived account opens on tap and has no long click`() {
        show(base.copy(recent = listOf(row), accounts = listOf(bank.copy(isArchived = true))))

        scrollToRecentRow()
        rule
            .onNodeWithText(text(R.string.transactions_uncategorized))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
            .performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RecentClicked("t1")), intents)
    }

    @Test
    fun `a swipe deletes the row`() {
        val swiped = mutableListOf<String>()
        show(base.copy(recent = listOf(row)), TransactionRowActions(onDelete = { id, _ -> swiped += id }))

        scrollToRecentRow()
        rule.onNodeWithText(text(R.string.transactions_uncategorized)).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(listOf("t1"), swiped)
    }

    @Test
    fun `a row on an archived account does not swipe`() {
        val swiped = mutableListOf<String>()
        val state = base.copy(recent = listOf(row), accounts = listOf(bank.copy(isArchived = true)))
        show(state, TransactionRowActions(onDelete = { id, _ -> swiped += id }))

        scrollToRecentRow()
        rule.onNodeWithText(text(R.string.transactions_uncategorized)).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), swiped)
    }

    @Test
    fun `recent view all opens the transactions tab`() {
        show(base.copy(recent = listOf(row)))

        scrollTo(text(R.string.overview_view_all))
        rule.onNodeWithText(text(R.string.overview_view_all)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.RecentViewAllClicked), intents)
    }

    @Test
    fun `recent rows are hidden while the accounts are unknown`() {
        show(base.copy(recent = listOf(row), accounts = null))

        rule.onAllNodesWithText(text(R.string.overview_recent)).assertCountEquals(0)
    }
}
