package io.github.toanhp123.finote.ui.common.component.overlay

import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var isVisible by mutableStateOf(true)
    private var dismissCount by mutableIntStateOf(0)

    private var dismissedCount by mutableIntStateOf(0)
    private var innerBackCount by mutableIntStateOf(0)
    private var screenBackCount by mutableIntStateOf(0)
    private var screenTapCount by mutableIntStateOf(0)

    private fun showSheet(
        initial: Boolean = true,
        content: @Composable () -> Unit = { Text("Sheet") },
    ) {
        isVisible = initial
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    BackHandler(enabled = true) { screenBackCount++ }
                    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { screenTapCount++ } })
                    FinoteBottomSheet(
                        isVisible = isVisible,
                        onDismiss = {
                            dismissCount++
                            isVisible = false
                        },
                        onDismissComplete = { dismissedCount++ },
                    ) { content() }
                }
            }
        }
        rule.waitForIdle()
    }

    // Cash-entry sub-pages put a BackHandler inside the sheet and rely on it winning over the sheet's own Back.
    @Test
    fun `a back handler inside the sheet wins`() {
        showSheet { BackHandler(enabled = true) { innerBackCount++ } }

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, innerBackCount)
        assertEquals(0, dismissCount)
    }

    // A nav-entry sheet (budget edit, new transaction) is visible from its first frame; it must slide in, not pop.
    @Test
    fun `a sheet shown from its first composition slides in`() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    FinoteBottomSheet(isVisible = true, onDismiss = {}) { Text("Sheet") }
                }
            }
        }
        // The first frame where the content is drawn at all.
        var early: Dp? = null
        repeat(FIRST_FRAMES) {
            if (early == null) {
                rule.mainClock.advanceTimeByFrame()
                early =
                    rule.onAllNodesWithText("Sheet").fetchSemanticsNodes().firstOrNull()?.let {
                        rule.onNodeWithText("Sheet").getBoundsInRoot().top
                    }
            }
        }

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val settled = rule.onNodeWithText("Sheet").getBoundsInRoot().top

        assertTrue("early $early should be below settled $settled", early!! > settled)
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
    fun `back over a sheet does not reach the screen`() {
        showSheet()

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, dismissCount)
        assertEquals(0, screenBackCount)
    }

    @Test
    fun `back reaches the screen once the sheet has closed`() {
        showSheet()
        Espresso.pressBack()
        rule.waitForIdle()

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, dismissCount)
        assertEquals(1, screenBackCount)
    }

    // The exit keeps the sheet composed for a moment; Back then must not fall through to the screen.
    @Test
    fun `back during the close animation is swallowed`() {
        showSheet()
        rule.mainClock.autoAdvance = false
        isVisible = false
        // The paused clock needs the snapshot applied by hand to see the write.
        Snapshot.sendApplyNotifications()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("Sheet").assertExists()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        assertEquals(0, screenBackCount)
        assertEquals(0, dismissCount)
    }

    @Test
    fun `back reaches the screen when the sheet starts hidden`() {
        showSheet(initial = false)

        Espresso.pressBack()
        rule.waitForIdle()

        assertEquals(1, screenBackCount)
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

    // The gap over the panel is part of the sheet's layout, but a tap there falls through to the scrim.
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

    /** Runs [during] on a paused clock [millis] into an opening, then lets everything settle. */
    private fun openThen(
        millis: Long,
        during: () -> Unit,
    ) {
        rule.mainClock.autoAdvance = false
        isVisible = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeBy(millis)
        during()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun tapOutside() = rule.onRoot().performTouchInput { click(Offset(centerX, 5f)) }

    @Test
    fun `every tap outside a sheet still opening dismisses it`() {
        showSheet(initial = false)

        for (opening in 1..3) {
            openThen(STILL_OPENING_MILLIS) { tapOutside() }

            assertEquals(opening, dismissCount)
            // One more from the first composition, which is hidden.
            assertEquals(opening + 1, dismissedCount)
            rule.onNodeWithText("Sheet").assertDoesNotExist()
        }
    }

    @Test
    fun `every swipe down on a sheet still opening dismisses it`() {
        showSheet(initial = false) { Box(Modifier.fillMaxWidth().height(300.dp).testTag("body")) }

        for (opening in 1..3) {
            openThen(STILL_OPENING_MILLIS) { rule.onNodeWithTag("body").performTouchInput { swipeDown() } }

            assertEquals(opening, dismissCount)
            assertEquals(opening + 1, dismissedCount)
        }
    }

    @Test
    fun `a sheet shown again while a tap outside closes it stays open`() {
        showSheet()
        rule.mainClock.autoAdvance = false
        tapOutside()
        rule.mainClock.advanceTimeBy(100)
        assertEquals(1, dismissCount)

        openThen(0) {}

        rule.onNodeWithText("Sheet").assertIsDisplayed()
        assertEquals(0, dismissedCount)
        tapOutside()
        rule.waitForIdle()
        assertEquals(2, dismissCount)
        assertEquals(1, dismissedCount)
    }

    @Test
    fun `a leaving sheet flicked back up still leaves`() {
        showSheet { Box(Modifier.fillMaxWidth().height(300.dp).testTag("body")) }
        for (millis in listOf(0L, 16L, 50L, 100L)) {
            val completed = dismissedCount
            isVisible = true
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
            rule.mainClock.autoAdvance = false
            isVisible = false
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeBy(millis)

            rule.onNodeWithTag("body").performTouchInput { swipeUp() }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            rule.onNodeWithTag("body").assertDoesNotExist()
            assertEquals("flicked $millis ms into the exit", completed + 1, dismissedCount)
        }
    }

    @Test
    fun `impatient taps do not hold up the exit and the next one reaches the screen`() {
        showSheet { Box(Modifier.fillMaxWidth().height(300.dp)) }
        rule.mainClock.autoAdvance = false
        tapOutside()
        val start = rule.mainClock.currentTime

        while (dismissedCount == 0 && rule.mainClock.currentTime - start < 3_000) {
            rule.mainClock.advanceTimeByFrame()
            if (dismissedCount == 0) tapOutside()
        }
        val exitMillis = rule.mainClock.currentTime - start
        val leaked = screenTapCount
        while (screenTapCount == leaked && rule.mainClock.currentTime - start < 3_000) {
            rule.mainClock.advanceTimeByFrame()
            tapOutside()
        }
        val blockedMillis = rule.mainClock.currentTime - start

        assertEquals("taps that fell through the leaving sheet", 0, leaked)
        assertTrue("exit $exitMillis ms, taps lost for $blockedMillis ms", blockedMillis <= MAX_BLOCKED_MILLIS)
        assertEquals(1, dismissCount)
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
            FinoteTheme {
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
            FinoteTheme {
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
    fun `title is a heading above the content`() {
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    FinoteBottomSheet(isVisible = true, onDismiss = {}, title = "Sheet title") { Text("Body") }
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Sheet title").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        val titleBottom = rule.onNodeWithText("Sheet title").getBoundsInRoot().bottom
        val bodyTop = rule.onNodeWithText("Body").getBoundsInRoot().top
        assertTrue("title=$titleBottom body=$bodyTop", titleBottom <= bodyTop)
    }

    // The override must wrap the host: the sheet draws in its own window and reads the density of the host.
    @Test
    @Config(qualifiers = "+w360dp-h640dp")
    fun `footer stays visible at font scale 2`() {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                FinoteTheme {
                    FinoteModalHost {
                        FinoteBottomSheet(
                            isVisible = true,
                            onDismiss = {},
                            title = "Sheet title",
                            footer = { Text("Save") },
                        ) {
                            Column { repeat(30) { Text("Line $it") } }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Line 0").assertIsDisplayed()
        rule.onNodeWithText("Save").assertIsDisplayed()
    }

    // With a footer the sheet drops the content's bottom padding and pads the footer's top `lg`, as `FinoteForm`
// does: the content and the footer are 16dp apart (D3). The padding below is what `FinoteBottomSheet` passes.
    @Test
    fun `footer sits lg below short content`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(
                        Modifier.align(Alignment.BottomCenter),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        footer = { Box(Modifier.fillMaxWidth().height(48.dp).testTag("footer")) },
                    ) {
                        Box(Modifier.fillMaxWidth().height(48.dp).testTag("content"))
                    }
                }
            }
        }

        val contentBottom = rule.onNodeWithTag("content").getUnclippedBoundsInRoot().bottom
        val footerTop = rule.onNodeWithTag("footer").getUnclippedBoundsInRoot().top
        assertEquals(16f, (footerTop - contentBottom).value, 0.01f)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun `footer sits lg below the scrolled content`() {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.fillMaxSize()) {
                    SheetSurface(
                        Modifier.align(Alignment.BottomCenter),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        footer = { Box(Modifier.fillMaxWidth().height(48.dp).testTag("footer")) },
                    ) {
                        Box(Modifier.fillMaxWidth().height(2000.dp).testTag("content"))
                    }
                }
            }
        }
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, Float.MAX_VALUE) }
        rule.waitForIdle()

        val contentBottom = rule.onNodeWithTag("content").getUnclippedBoundsInRoot().bottom
        val footerTop = rule.onNodeWithTag("footer").getUnclippedBoundsInRoot().top
        assertEquals(16f, (footerTop - contentBottom).value, 0.01f)
    }

    @Test
    fun `footer clears the keyboard`() {
        val imeHeight = 300.dp
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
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

private const val FIRST_FRAMES = 10
private const val STILL_OPENING_MILLIS = 200L
private const val MAX_BLOCKED_MILLIS = 600L
