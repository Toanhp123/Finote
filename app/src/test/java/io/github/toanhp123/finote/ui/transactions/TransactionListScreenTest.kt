package io.github.toanhp123.finote.ui.transactions

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.BalanceDrift
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import io.github.toanhp123.finote.ui.common.component.layout.TopBarDividerShown
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionListScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 11, 4)
    private val loaded = TransactionListState(isLoading = false, today = today)

    private fun show(
        state: TransactionListState,
        onIntent: (TransactionListIntent) -> Unit = {},
        onAddTransaction: (TransactionType) -> Unit = {},
        onOpenSearch: () -> Unit = {},
    ) = rule.setContent {
        FinoteTheme {
            TransactionListScreen(
                state = state,
                onIntent = onIntent,
                onAddTransaction = onAddTransaction,
                onOpenSearch = onOpenSearch,
            )
        }
    }

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    // One row per day, the newest first, so the list is longer than the screen.
    private fun withDays(count: Int) =
        loaded.copy(
            days =
                groupByDay(
                    List(count) { tx(TransactionType.EXPENSE, 10_000, at = DAY_MS * (count - it)).copy(id = "t$it") },
                    ZoneOffset.UTC,
                    null,
                ),
        )

    @Test
    fun `search entry is one button read once`() {
        var opened = 0
        show(loaded, onOpenSearch = { opened++ })
        val hint = text(R.string.search_title)

        rule.onAllNodesWithText(hint).assertCountEquals(1)
        rule.onAllNodesWithContentDescription(hint).assertCountEquals(0)
        rule
            .onNode(
                hasText(hint) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
            ).performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `top bar has no search icon`() {
        show(loaded)

        // The hint is text; an icon button would carry it as a description.
        rule.onAllNodesWithContentDescription(text(R.string.search_title)).assertCountEquals(0)
        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).assertIsDisplayed()
    }

    @Test
    fun `plus opens add expense`() {
        val types = mutableListOf<TransactionType>()
        show(loaded, onAddTransaction = { types += it })

        rule.onNodeWithContentDescription(text(R.string.overview_add_cd)).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }

    @Test
    fun `banners scroll inside the list, the search entry and the chips stay`() {
        val banner = context.resources.getQuantityString(R.plurals.inbox_banner_message, 2, 2)
        show(withDays(DAYS).copy(inboxBannerCount = 2))
        rule.onNodeWithText(banner).assertIsDisplayed()

        // The banners come first, then one item per day.
        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToIndex(FIRST_DAY_INDEX + DAYS - 1)

        rule.onNodeWithText(banner).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.search_title)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.transactions_all)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp")
    fun `on a short window the search entry and the chips scroll with the list`() {
        show(withDays(DAYS))
        rule.onNodeWithText(text(R.string.search_title)).assertIsDisplayed()

        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToIndex(DAYS)

        rule.onNodeWithText(text(R.string.search_title)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.transactions_all)).assertDoesNotExist()
    }

    @Test
    fun `a list at its top stays there when a newer day is added`() {
        val days = withDays(DAYS).days
        var state by mutableStateOf(loaded.copy(days = days.drop(1)))
        rule.setContent { FinoteTheme { TransactionListScreen(state = state, onIntent = {}) } }
        rule.waitForIdle()

        state = state.copy(days = days)

        rule
            .onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown))
            .assert(SemanticsMatcher.expectValue(TopBarDividerShown, false))
    }

    @Test
    fun `another filter opens its list at the top`() {
        var state by mutableStateOf(withDays(DAYS))
        rule.setContent { FinoteTheme { TransactionListScreen(state = state, onIntent = {}) } }
        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown))
        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToIndex(DAYS)
        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, true))

        state = state.copy(isPendingOnly = true)

        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, false))
    }

    @Test
    fun `divider shows after scrolling`() {
        show(withDays(DAYS))
        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown))
        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, false))

        rule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performTouchInput { swipeUp() }

        bar.assert(SemanticsMatcher.expectValue(TopBarDividerShown, true))
    }

    @Test
    fun `empty all offers add transaction`() {
        val types = mutableListOf<TransactionType>()
        show(loaded, onAddTransaction = { types += it })

        rule.onNodeWithText(text(R.string.transactions_empty)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.overview_add_expense)).performClick()

        assertEquals(listOf(TransactionType.EXPENSE), types)
    }

    @Test
    fun `empty pending has no action`() {
        show(loaded.copy(isPendingOnly = true))

        rule.onNodeWithText(text(R.string.transactions_empty_pending)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.overview_add_expense)).assertDoesNotExist()
    }

    @Test
    fun `reconcile sheet of a card asks for the debt and submits it negated`() {
        val card = testAccount("card", initialBalance = -1_200_000, type = AccountType.CREDIT_CARD)
        val intents = mutableListOf<TransactionListIntent>()
        show(
            loaded.copy(reconcilingAccountId = card.id, accountsById = mapOf(card.id to card)),
            onIntent = { intents += it },
        )

        rule.onNodeWithText(text(R.string.account_card_debt)).assertExists()
        rule.onNodeWithText(text(R.string.reconcile_title)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.reconcile_debt_field)).assertExists()
        rule.onNodeWithText(text(R.string.reconcile_field)).assertDoesNotExist()
        listOf("5", "000").forEach { rule.onNodeWithText(it).performScrollTo().performClick() }
        rule.onNodeWithText(text(R.string.cash_entry_save)).performClick()

        assertEquals(listOf<TransactionListIntent>(TransactionListIntent.ReconcileSubmitted(-5_000)), intents)
    }

    @Test
    fun `drift banner of a card speaks of its debt`() {
        val card = testAccount("card", type = AccountType.CREDIT_CARD)
        show(loaded.copy(drifts = listOf(BalanceDrift(card.id)), accountsById = mapOf(card.id to card)))

        rule.onNodeWithText(text(R.string.balance_drift_card_message, card.name)).assertExists()
        rule.onNodeWithContentDescription(text(R.string.balance_drift_card_adjust_cd, card.name)).assertExists()
        rule.onNodeWithText(text(R.string.balance_drift_adjust)).assertDoesNotExist()
    }

    @Test
    fun `drift banner of a bank account speaks of its balance`() {
        val bank = testAccount("bank")
        show(loaded.copy(drifts = listOf(BalanceDrift(bank.id)), accountsById = mapOf(bank.id to bank)))

        rule.onNodeWithText(text(R.string.balance_drift_message, bank.name)).assertExists()
        rule.onNodeWithText(text(R.string.balance_drift_card_adjust)).assertDoesNotExist()
    }

    @Test
    fun `error state retries`() {
        val intents = mutableListOf<TransactionListIntent>()
        show(loaded.copy(hasError = true), onIntent = { intents += it })

        // The shared error text, as on every screen: no per-screen string.
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).performClick()

        assertEquals(listOf<TransactionListIntent>(TransactionListIntent.RetryClicked), intents)
    }
}

private const val DAY_MS = 86_400_000L
private const val DAYS = 30
private const val FIRST_DAY_INDEX = 1
