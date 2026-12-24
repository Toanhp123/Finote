package io.github.toanhp123.finote.ui.settings.accounts.component

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class AccountRowTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // The two 48dp buttons of the suggestion sit in the row's md padding, so the strip is as tall as its text needs
    // (a 48dp floor), not the text plus the 48dp boxes plus 24dp (72dp).
    @Test
    fun `the suggestion row is not taller than its text or a touch target`() {
        rule.setContent {
            FinoteTheme {
                AccountRow(
                    account = testAccount(name = "Cash"),
                    onIntent = {},
                    onOpenMenu = { _, _ -> },
                    modifier = Modifier.testTag("row"),
                    partner = testAccount(id = "acc-2", name = "Wallet"),
                )
            }
        }

        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val text =
            rule
                .onNodeWithText(context.getString(R.string.accounts_suggestion_text, "Wallet"), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        val touchTarget = 48f
        val padding = 24f
        val strip = row.height.value - touchTarget
        assertEquals("strip height", maxOf(touchTarget, text.height.value + padding), strip, 0.5f)
    }

    @Test
    fun `a card row shows its due date, an ignored one keeps the ignored label`() {
        val card = testAccount(type = AccountType.CREDIT_CARD)
        val due = LocalDate.of(2026, 1, 5)
        rule.setContent {
            FinoteTheme {
                Column {
                    AccountRow(account = card, onIntent = {}, onOpenMenu = { _, _ -> }, nextDue = due)
                    AccountRow(
                        account = card.copy(isIgnored = true),
                        onIntent = {},
                        onOpenMenu = { _, _ -> },
                        nextDue = due,
                    )
                }
            }
        }

        // The test locale is en-US: month before day.
        rule.onNodeWithText(context.getString(R.string.accounts_due_date, "01/05")).assertExists()
        rule.onNodeWithText(context.getString(R.string.accounts_ignored_label)).assertExists()
    }
}
