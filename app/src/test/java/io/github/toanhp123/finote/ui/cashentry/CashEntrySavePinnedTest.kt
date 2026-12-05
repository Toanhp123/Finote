package io.github.toanhp123.finote.ui.cashentry

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.component.CashEntrySaveButton
import io.github.toanhp123.finote.ui.cashentry.component.isSavePinned
import io.github.toanhp123.finote.ui.common.component.overlay.SheetSurface
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class CashEntrySavePinnedTest {
    @get:Rule
    val rule = createComposeRule()

    private val save = ApplicationProvider.getApplicationContext<Context>().getString(R.string.cash_entry_save)
    private val fromLog = CashEntryState(date = LocalDate.of(2025, 3, 3), sourceText = SourceText("Card", "Payment"))

    // The sheet as the route builds it: the footer holds Save only when the state pins it.
    private fun show(state: CashEntryState) {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(
                        Modifier.align(Alignment.BottomCenter),
                        footer = if (state.isSavePinned) ({ CashEntrySaveButton(state, onIntent = {}) }) else null,
                    ) {
                        CashEntryScreen(state = state, onIntent = {}, onPageClose = {})
                    }
                }
            }
        }
    }

    @Test
    fun `from log on the keypad page shows exactly one Save`() {
        show(fromLog)

        rule.onAllNodesWithText(save).assertCountEquals(1)
    }

    @Test
    fun `from log on the note page shows no Save`() {
        show(fromLog.copy(page = CashEntryPage.NOTE))

        rule.onAllNodesWithText(save).assertCountEquals(0)
    }

    @Test
    fun `a manual entry on the keypad page shows exactly one Save`() {
        show(fromLog.copy(sourceText = null))

        rule.onAllNodesWithText(save).assertCountEquals(1)
    }
}
