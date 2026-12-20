package io.github.toanhp123.finote.ui.common.component.control

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.search.SearchIntent
import io.github.toanhp123.finote.ui.search.SearchPicker
import io.github.toanhp123.finote.ui.search.SearchState
import io.github.toanhp123.finote.ui.search.component.SearchFilterChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * D3 gaps measure to the visible pill, so the chip lays out as the pill. The 48dp touch target is Compose's own
 * minimum touch target: a tap up to 6dp above or below the pill still lands on it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteChipTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val timeLabel = context.getString(R.string.search_time)
    private val intents = mutableListOf<SearchIntent>()

    // The Search screen's own row: a field above, the chips at `md` under it, `xl` of room below.
    private fun showSearchRow() {
        rule.setContent {
            FinoteTheme {
                Column {
                    Box(Modifier.fillMaxWidth().height(48.dp))
                    SearchFilterChips(
                        state =
                            SearchState(
                                filter = SearchFilter(),
                                isLoading = false,
                                today = LocalDate.of(2026, 11, 4),
                            ),
                        onIntent = { intents += it },
                        modifier = Modifier.padding(top = FinoteTheme.spacing.md, bottom = FinoteTheme.spacing.xl),
                    )
                }
            }
        }
    }

    private fun tapOutside(
        dpAbove: Float? = null,
        dpBelow: Float? = null,
    ) {
        rule.onNodeWithText(timeLabel).performTouchInput {
            val y = if (dpAbove != null) -dpAbove.dp.toPx() else height + dpBelow!!.dp.toPx()
            click(Offset(centerX, y))
        }
    }

    @Test
    fun `a chip is as tall as its pill, not a touch target`() {
        showSearchRow()

        val chip = rule.onNodeWithText(timeLabel).getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(timeLabel, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals("chip height", (text.height + FinoteSpacing().sm * 2).value, chip.height.value, 0.5f)
        assertTrue("chip height ${chip.height}", chip.height < FinoteSizes().touchTarget)
    }

    @Test
    fun `a tap above the pill, outside its layout bounds, selects the chip`() {
        showSearchRow()

        tapOutside(dpAbove = 4f)

        assertEquals(listOf<SearchIntent>(SearchIntent.ChipClicked(SearchPicker.TIME)), intents)
    }

    @Test
    fun `a tap below the pill, outside its layout bounds, selects the chip`() {
        showSearchRow()

        tapOutside(dpBelow = 4f)

        assertEquals(listOf<SearchIntent>(SearchIntent.ChipClicked(SearchPicker.TIME)), intents)
    }

    // The touch box is 48dp, not the whole gap: 8dp out is past the 6dp that a 36dp pill gains on each side.
    @Test
    fun `a tap well outside the touch target misses the chip`() {
        showSearchRow()

        tapOutside(dpAbove = 8f)

        assertTrue(intents.isEmpty())
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test
    fun `a chip in a wrapped row is hit above its pill too`() {
        var clicked = 0
        rule.setContent {
            FinoteTheme {
                FlowRow(modifier = Modifier.padding(FinoteTheme.spacing.lg)) {
                    FinoteChip(text = "Food", selected = false, onClick = { clicked++ })
                }
            }
        }

        rule.onNodeWithText("Food").performTouchInput { click(Offset(centerX, -4.dp.toPx())) }

        assertEquals(1, clicked)
    }

    // The text line is shorter than the 20dp icon below font scale 1, so the pill is sized by a minimum content height.
    @Test
    fun `chips with and without an icon are the same height below font scale 1`() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 0.85f)) {
                FinoteTheme {
                    Row {
                        FinoteChip(
                            text = "Total",
                            selected = false,
                            onClick = {},
                            modifier = Modifier.testTag("plain"),
                        )
                        FinoteChip(
                            text = "Food",
                            selected = false,
                            onClick = {},
                            modifier = Modifier.testTag("icon"),
                            iconRes = R.drawable.ic_restaurant,
                        )
                    }
                }
            }
        }

        val plain = rule.onNodeWithTag("plain").getUnclippedBoundsInRoot()
        val icon = rule.onNodeWithTag("icon").getUnclippedBoundsInRoot()
        assertEquals("chip height", plain.height.value, icon.height.value, 0.01f)
    }
}
