package io.github.toanhp123.finote.ui.cashentry

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.component.CashEntrySaveButton
import io.github.toanhp123.finote.ui.cashentry.component.isSavePinned
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.SheetSurface
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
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
            FinoteTheme {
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

    private var sheetPaddingDp = 0f
    private var routeState by mutableStateOf(CashEntryState(date = LocalDate.of(2025, 3, 3)))

    // The sheet as the route builds it: FinoteBottomSheet in a modal host, Save measured and passed to the pages.
    private fun showRoute() {
        rule.setContent {
            FinoteTheme {
                sheetPaddingDp = FinoteTheme.spacing.lg.value
                FinoteModalHost {
                    var saveHeightPx by remember { mutableIntStateOf(0) }
                    FinoteBottomSheet(
                        modifier = Modifier.testTag(SHEET_TAG),
                        isVisible = true,
                        onDismiss = {},
                        footer =
                            if (routeState.isSavePinned) {
                                {
                                    CashEntrySaveButton(
                                        routeState,
                                        onIntent = {},
                                        modifier = Modifier.onSizeChanged { saveHeightPx = it.height },
                                    )
                                }
                            } else {
                                null
                            },
                    ) {
                        CashEntryScreen(
                            routeState,
                            onIntent = {},
                            onPageClose = {},
                            modifier = Modifier.testTag(PAGE_TAG),
                            pinnedSaveHeightPx = saveHeightPx,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun sheetFrame(): List<Float> =
        rule.onNodeWithTag(SHEET_TAG).getBoundsInRoot().let { listOf(it.top.value, (it.bottom - it.top).value) }

    // The room between the bottom of the page and the bottom of the sheet: the sheet padding, and no blank band.
    private fun roomBelowPage(): Float =
        rule
            .onNodeWithTag(SHEET_TAG)
            .getBoundsInRoot()
            .bottom.value -
            rule
                .onNodeWithTag(PAGE_TAG)
                .getBoundsInRoot()
                .bottom.value

    // Every frame of the swap, keypad -> page -> keypad, must draw the sheet where it settled.
    private fun assertSheetStaysPut(page: CashEntryPage) {
        showRoute()
        val settled = sheetFrame()
        val seen = mutableListOf<String>()
        rule.mainClock.autoAdvance = false
        listOf(page, CashEntryPage.KEYPAD).forEach { target ->
            routeState = routeState.copy(page = target)
            repeat(SWAP_FRAMES) { frame ->
                rule.mainClock.advanceTimeByFrame()
                val now = sheetFrame()
                if (now != settled) seen += "$target frame ${frame + 1}: (top, height) $now, settled $settled"
            }
            // A sub-page at rest fills the sheet: only the sheet padding is left under it, no band as tall as Save.
            if (target != CashEntryPage.KEYPAD && roomBelowPage() > sheetPaddingDp + ROUNDING_DP) {
                seen += "$target at rest: ${roomBelowPage()}dp below the page, the sheet padding is $sheetPaddingDp"
            }
        }
        assertEquals("the sheet moved on a page swap", emptyList<String>(), seen)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `the sheet stays put from the keypad to the category page and back`() =
        assertSheetStaysPut(CashEntryPage.CATEGORY)

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `the sheet stays put from the keypad to the note page and back`() = assertSheetStaysPut(CashEntryPage.NOTE)

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `the sheet stays put from the keypad to the date page and back`() = assertSheetStaysPut(CashEntryPage.DATE)

    @Test
    fun `the sheet stays put on a short screen`() = assertSheetStaysPut(CashEntryPage.NOTE)
}

private const val SHEET_TAG = "cashEntrySheet"
private const val PAGE_TAG = "cashEntryPage"
private const val ROUNDING_DP = 1f
private const val SWAP_FRAMES = 40
