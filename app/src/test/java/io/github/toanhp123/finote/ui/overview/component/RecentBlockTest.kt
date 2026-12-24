package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.attentionCategory
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class RecentBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val bank = testAccount(id = "a1", name = "Alpha bank")
    private val food = attentionCategory("c1", "Food")
    private val clicked = mutableListOf<String>()
    private val pressed = mutableListOf<String>()
    private var viewAllClicks = 0

    private fun tx(
        id: String,
        accountId: String = "a1",
        categoryId: String? = null,
        type: TransactionType = TransactionType.EXPENSE,
    ) = Transaction(
        id = id,
        amount = 50_000,
        feeAmount = 0,
        type = type,
        adjustmentDirection = AdjustmentDirection.IN.takeIf { type == TransactionType.ADJUSTMENT },
        accountId = accountId,
        toAccountId = null,
        timestamp = 0,
        deletedAt = null,
        createdAt = 0,
        updatedAt = 0,
        categoryId = categoryId,
    )

    private fun show(
        recent: List<Transaction>,
        accounts: List<Account> = listOf(bank),
        categories: List<Category> = listOf(food),
    ) = rule.setContent {
        FinoteTheme {
            RecentBlock(
                recent = recent,
                accounts = accounts,
                categoriesById = categories.associateBy { it.id },
                onRowClick = { clicked += it },
                rowActions = TransactionRowActions(onOpenMenu = { id, _ -> pressed += id }),
                onViewAll = { viewAllClicks++ },
            )
        }
    }

    private fun text(id: Int) = context.getString(id)

    @Test
    fun `three rows show their account in the subtitle under the heading`() {
        show(listOf(tx("t1", categoryId = "c1"), tx("t2"), tx("t3")))

        rule.onNodeWithText(text(R.string.overview_recent)).assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
        rule.onAllNodesWithText("Alpha bank").assertCountEquals(3)
    }

    @Test
    fun `a row without a category reads as uncategorized`() {
        show(listOf(tx("t1")))

        rule.onNodeWithText(text(R.string.transactions_uncategorized)).assertIsDisplayed()
    }

    @Test
    fun `a tap on a row sends its id`() {
        show(listOf(tx("t1", categoryId = "c1"), tx("t2")))

        rule.onNodeWithText("Food").performClick()

        assertEquals(listOf("t1"), clicked)
    }

    @Test
    fun `a long press on a row sends its id`() {
        show(listOf(tx("t1", categoryId = "c1"), tx("t2", type = TransactionType.ADJUSTMENT)))

        rule.onNodeWithText("Food").performTouchInput { longClick() }
        rule.onNodeWithText(text(R.string.transactions_adjustment)).performTouchInput { longClick() }

        assertEquals(listOf("t1", "t2"), pressed)
        assertEquals(emptyList<String>(), clicked)
    }

    @Test
    fun `a row of an archived account opens on tap and has no long click`() {
        val archived = testAccount(id = "a2", name = "Old bank").copy(isArchived = true)
        show(listOf(tx("t1", accountId = "a2", categoryId = "c1")), accounts = listOf(bank, archived))

        rule.onNodeWithText("Old bank").assertIsDisplayed()
        rule
            .onNodeWithText("Food")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
            .performClick()

        assertEquals(listOf("t1"), clicked)
    }

    @Test
    fun `view all is in the heading without a count`() {
        show(listOf(tx("t1")))

        rule.onNodeWithText(text(R.string.overview_view_all)).performClick()

        assertEquals(1, viewAllClicks)
    }

    @Test
    fun `no row hides the block`() {
        show(emptyList())

        rule.onAllNodesWithText(text(R.string.overview_recent)).assertCountEquals(0)
        rule.onAllNodesWithText(text(R.string.overview_view_all)).assertCountEquals(0)
    }
}
