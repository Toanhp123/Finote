package io.github.toanhp123.finote.ui.transactions

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.adjustment
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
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
class TransactionListMenuTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intents = mutableListOf<TransactionListIntent>()
    private val pressed = mutableListOf<String>()
    private val swiped = mutableListOf<String>()

    private fun show(row: Transaction) {
        val account = testAccount(A)
        val archived = testAccount(B).copy(isArchived = true)
        val state =
            TransactionListState(
                isLoading = false,
                today = LocalDate.of(2026, 11, 4),
                accounts = listOf(account),
                accountsById = listOf(account, archived).associateBy { it.id },
                days = groupByDay(listOf(row), ZoneOffset.UTC, null),
            )
        rule.setContent {
            FinoteTheme {
                TransactionListScreen(
                    state = state,
                    onIntent = { intents += it },
                    rowActions = TransactionRowActions({ id, _ -> pressed += id }, { id, _ -> swiped += id }),
                )
            }
        }
    }

    private fun row(id: Int) = rule.onNodeWithText(context.getString(id))

    @Test
    fun `a long press reports the row`() {
        show(tx(TransactionType.EXPENSE, 10_000).copy(id = "e"))

        row(R.string.transactions_uncategorized).performTouchInput { longClick() }

        assertEquals(listOf("e"), pressed)
        assertEquals(emptyList<TransactionListIntent>(), intents)
    }

    @Test
    fun `an adjustment opens its detail on tap`() {
        show(adjustment(AdjustmentDirection.OUT, 10_000).copy(id = "adj"))

        row(R.string.transactions_adjustment).performClick()

        assertEquals(listOf<TransactionListIntent>(TransactionListIntent.RowClicked("adj")), intents)
    }

    @Test
    fun `a row on an archived account opens on tap and has no long click`() {
        show(tx(TransactionType.EXPENSE, 10_000, account = B).copy(id = "old"))

        row(R.string.transactions_uncategorized)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
            .performClick()

        assertEquals(listOf<TransactionListIntent>(TransactionListIntent.RowClicked("old")), intents)
    }

    @Test
    fun `a swipe deletes the row`() {
        show(tx(TransactionType.EXPENSE, 10_000).copy(id = "e"))

        row(R.string.transactions_uncategorized).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(listOf("e"), swiped)
    }

    @Test
    fun `a row on an archived account does not swipe`() {
        show(tx(TransactionType.EXPENSE, 10_000, account = B).copy(id = "old"))

        row(R.string.transactions_uncategorized).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), swiped)
    }

    @Test
    fun `an adjustment does not swipe`() {
        show(adjustment(AdjustmentDirection.OUT, 10_000).copy(id = "adj"))

        row(R.string.transactions_adjustment).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(emptyList<String>(), swiped)
    }
}
