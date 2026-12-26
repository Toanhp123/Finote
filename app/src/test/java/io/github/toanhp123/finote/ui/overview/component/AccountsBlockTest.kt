package io.github.toanhp123.finote.ui.overview.component

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.logic.AccountTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

private const val BLOCK_TAG = "block"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class AccountsBlockTest {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intents = mutableListOf<OverviewIntent>()
    private val cash = AccountTile.Single(testAccount(id = "cash", name = "Cash", initialBalance = 250_000), null)
    private val card =
        AccountTile.Single(
            testAccount(id = "card", name = "Visa", initialBalance = -1_200_000, type = AccountType.CREDIT_CARD),
            LocalDate.of(2026, 12, 5),
        )
    private val bank = AccountTile.Bank("vcb", "Vietcombank", count = 2, total = 8_000_000)
    private val shown = NetWorthCardUi.Shown(total = 9_000_000, change = null)

    private fun show(
        tiles: List<AccountTile>,
        netWorth: () -> NetWorthCardUi = { shown },
        fontScale: () -> Float = { 1f },
    ) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale())) {
            FinoteTheme {
                Box(Modifier.testTag(BLOCK_TAG)) { AccountsBlock(tiles, netWorth(), { intents += it }) }
            }
        }
    }

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0])

    private fun tile(name: String) = rule.onNode(hasClickAction() and hasText(name))

    private fun netWorthTitle() = context.getString(R.string.net_worth_title)

    @Test
    fun `a tap on a single account sends its id`() {
        show(listOf(cash))

        tile("Cash").performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.AccountClicked("cash")), intents)
    }

    @Test
    fun `a tap on a bank card or on view all opens the accounts page`() {
        show(listOf(bank))

        tile("Vietcombank").performClick()
        rule.onNodeWithText(context.getString(R.string.overview_view_all)).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.AccountsClicked, OverviewIntent.AccountsClicked), intents)
    }

    @Test
    fun `a tap on the net worth row opens net worth`() {
        show(listOf(cash))

        tile(netWorthTitle()).performClick()

        assertEquals(listOf<OverviewIntent>(OverviewIntent.NetWorthClicked), intents)
    }

    // One node per card, so a screen reader says the name, the amount and the second line at once.
    @Test
    fun `each card is one button with its name, amount and due date or count`() {
        show(listOf(card, bank))
        val count = context.resources.getQuantityString(R.plurals.accounts_group_count, 2, 2)
        val visa = hasClickAction() and hasText("Visa") and hasText(money(-1_200_000)) and hasText("Đến hạn 05/12")
        val vietcombank =
            hasClickAction() and hasText("Vietcombank") and hasText(money(8_000_000)) and hasText(count)

        rule.onNode(visa).assertHeightIsAtLeast(48.dp)
        rule.onNode(hasScrollAction()).performScrollToNode(vietcombank)
        rule.onNode(vietcombank).assertExists()
    }

    @Test
    fun `a card without a second line is as tall as one with it`() {
        show(listOf(cash, card))

        val plain = tile("Cash").getUnclippedBoundsInRoot().height
        val dated = tile("Visa").getUnclippedBoundsInRoot().height

        assertEquals(dated.value, plain.value, 0.5f)
    }

    @Test
    fun `no tile hides the heading and the cards and keeps the net worth row`() {
        show(emptyList())

        rule.onNodeWithText(context.getString(R.string.settings_accounts_title)).assertDoesNotExist()
        rule.onNode(hasScrollAction()).assertDoesNotExist()
        tile(netWorthTitle()).assertExists()
    }

    @Test
    fun `a hidden net worth keeps the cards alone`() {
        show(listOf(cash), netWorth = { NetWorthCardUi.Hidden })

        tile("Cash").assertExists()
        rule.onNodeWithText(netWorthTitle()).assertDoesNotExist()
    }

    @Test
    fun `the net worth row is as tall while it loads as with its total`() {
        var netWorth by mutableStateOf<NetWorthCardUi>(NetWorthCardUi.Loading)
        show(emptyList(), netWorth = { netWorth })
        rule.onNodeWithText(netWorthTitle()).assertExists()
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
        val loading = rule.onNodeWithTag(BLOCK_TAG).getUnclippedBoundsInRoot().height

        netWorth = shown
        rule.waitForIdle()

        assertEquals(
            rule
                .onNodeWithTag(BLOCK_TAG)
                .getUnclippedBoundsInRoot()
                .height.value,
            loading.value,
            1f,
        )
    }

    @Test
    fun `a long amount at font 2 is shrunk, never cut`() {
        val rich = AccountTile.Single(testAccount(id = "r", name = "Savings", initialBalance = 999_999_999_999), null)
        show(listOf(rich), netWorth = { NetWorthCardUi.Hidden }, fontScale = { 2f })

        val layout = rule.textLayout(money(999_999_999_999), useUnmergedTree = true)

        assertFalse(layout.hasVisualOverflow)
    }

    @Test
    fun `a card grows with the font scale, up to the screen less both margins`() {
        var scale by mutableFloatStateOf(1f)
        show(listOf(cash), netWorth = { NetWorthCardUi.Hidden }, fontScale = { scale })

        fun width() = tile("Cash").getUnclippedBoundsInRoot().width.value
        assertEquals(148f, width(), 0.5f)

        scale = 1.5f
        rule.waitForIdle()
        assertEquals(222f, width(), 0.5f)

        // 3 times 148 is wider than the block, which has the screen's 360 here: the test adds no margin.
        scale = 3f
        rule.waitForIdle()
        assertEquals(360f, width(), 0.5f)
    }

    // The row bleeds past the side margin it is given, so cards scroll off the screen edge and not at the margin.
    @Test
    fun `the cards reach past the block's side margin`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.padding(horizontal = FinoteTheme.spacing.lg)) {
                    AccountsBlock(listOf(cash, card, bank), NetWorthCardUi.Hidden, {})
                }
            }
        }

        val row = rule.onNode(hasScrollAction()).getUnclippedBoundsInRoot()
        val first = tile("Cash").getUnclippedBoundsInRoot()

        assertEquals(0f, row.left.value, 0.5f)
        assertEquals(360f, row.right.value, 0.5f)
        assertEquals(16f, first.left.value, 0.5f)
        assertTrue(tile("Visa").getUnclippedBoundsInRoot().left > first.right)
    }

    // A third card starting exactly at the screen edge would be unseen; a part of it says that the row scrolls.
    @Test
    fun `at 360dp a part of the third card shows that the row scrolls`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.padding(horizontal = FinoteTheme.spacing.lg)) {
                    AccountsBlock(listOf(cash, card, bank), NetWorthCardUi.Hidden, {})
                }
            }
        }

        val third = tile("Vietcombank").getUnclippedBoundsInRoot()

        assertTrue("the third card starts on screen", third.left.value < 360f - 1f)
        assertTrue("and runs past its edge", third.right.value > 360f)
    }

    @Test
    fun `a row without any second line reserves no room for one`() {
        val other = AccountTile.Single(testAccount(id = "o", name = "Other", initialBalance = 1), null)
        var tiles by mutableStateOf<List<AccountTile>>(listOf(cash, other))
        rule.setContent { FinoteTheme { AccountsBlock(tiles, NetWorthCardUi.Hidden, {}) } }
        val plain = tile("Cash").getUnclippedBoundsInRoot().height

        tiles = listOf(cash, card)
        rule.waitForIdle()

        assertTrue("one dated card gives every card the line", tile("Cash").getUnclippedBoundsInRoot().height > plain)
    }
}
