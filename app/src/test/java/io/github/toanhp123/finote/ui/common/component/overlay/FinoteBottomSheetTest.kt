package io.github.toanhp123.finote.ui.common.component.overlay

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteBottomSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private var isVisible by mutableStateOf(true)
    private var dismissCount by mutableIntStateOf(0)

    private var dismissedCount by mutableIntStateOf(0)

    private fun showSheet(initial: Boolean = true) {
        isVisible = initial
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                FinoteBottomSheet(
                    isVisible = isVisible,
                    onDismiss = {
                        dismissCount++
                        isVisible = false
                    },
                    onDismissComplete = { dismissedCount++ },
                ) { Text("Sheet") }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `caller hide does not call onDismiss`() {
        showSheet()

        isVisible = false
        rule.waitForIdle()

        assertEquals(0, dismissCount)
    }

    @Test
    fun `back press calls onDismiss while visible`() {
        showSheet()

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, dismissCount)
    }

    @Test
    fun `caller hide calls onDismissComplete after the animation`() {
        showSheet()

        isVisible = false
        rule.waitForIdle()

        assertEquals(0, dismissCount)
        assertEquals(1, dismissedCount)
    }

    @Test
    fun `user dismiss calls onDismiss then onDismissComplete`() {
        showSheet()

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, dismissCount)
        assertEquals(1, dismissedCount)
    }

    @Test
    fun `scrim tap during the exit still calls onDismissComplete once`() {
        showSheet()

        isVisible = false
        rule.mainClock.autoAdvance = false
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Sheet").performTouchInput { click(Offset(centerX, -200f)) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(1, dismissedCount)
    }

    // The gap over the panel is part of the sheet's layout: the scrim never gets a tap there.
    @Test
    fun `a tap just above the panel dismisses`() {
        showSheet()

        rule.onNodeWithText("Sheet").performTouchInput { click(Offset(centerX, -40f)) }
        rule.waitForIdle()

        assertEquals(1, dismissCount)
    }

    @Test
    fun `re-show during the exit does not call onDismissComplete`() {
        showSheet()

        isVisible = false
        rule.mainClock.autoAdvance = false
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        isVisible = true
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(0, dismissedCount)
    }

    @Test
    fun `first composition hidden calls onDismissComplete`() {
        showSheet(initial = false)

        assertEquals(1, dismissedCount)
        assertEquals(0, dismissCount)
    }

    // The sheet's own window needs a real device check (spec 5.5); this one pins the padding of the surface itself.
    @Test
    fun `sheet content clears the keyboard`() {
        val imeHeight = 300.dp
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(Modifier.align(Alignment.BottomCenter)) {
                        Box(Modifier.fillMaxWidth().height(48.dp).testTag("last"))
                    }
                }
            }
        }
        rule.runOnUiThread {
            val ime = (imeHeight.value * view.resources.displayMetrics.density).toInt()
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime))
                    .setVisible(WindowInsetsCompat.Type.ime(), true)
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()

        val windowHeight = rule.onRoot().getBoundsInRoot().bottom
        val lastBottom = rule.onNodeWithTag("last").getBoundsInRoot().bottom
        assertTrue("last=$lastBottom window=$windowHeight", lastBottom <= windowHeight - imeHeight)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun `footer stays visible when content overflows`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(Modifier.align(Alignment.BottomCenter), footer = { Text("Footer") }) {
                        Box(Modifier.fillMaxWidth().height(2000.dp))
                    }
                }
            }
        }

        rule.onNodeWithText("Footer").assertIsDisplayed()
    }

    @Test
    fun `footer clears the keyboard`() {
        val imeHeight = 300.dp
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FinoteTheme(dynamicColor = false) {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(
                        Modifier.align(Alignment.BottomCenter),
                        footer = { Box(Modifier.fillMaxWidth().height(48.dp).testTag("footer")) },
                    ) {
                        Box(Modifier.fillMaxWidth().height(2000.dp))
                    }
                }
            }
        }
        rule.runOnUiThread {
            val ime = (imeHeight.value * view.resources.displayMetrics.density).toInt()
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime))
                    .setVisible(WindowInsetsCompat.Type.ime(), true)
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()

        val windowHeight = rule.onRoot().getBoundsInRoot().bottom
        val footerBottom = rule.onNodeWithTag("footer").getBoundsInRoot().bottom
        assertTrue("footer=$footerBottom window=$windowHeight", footerBottom <= windowHeight - imeHeight)
    }
}
