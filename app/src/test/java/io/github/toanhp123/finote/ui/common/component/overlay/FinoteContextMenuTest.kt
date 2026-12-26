package io.github.toanhp123.finote.ui.common.component.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.finance.transactionDays
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteContextMenuTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 11, 5)
    private var ids by mutableStateOf(listOf("A", "B", "C"))
    private var source by mutableStateOf<MenuSource?>(null)
    private var isMenuVisible by mutableStateOf(false)
    private var isMenuComposed by mutableStateOf(true)
    private var itemCount by mutableIntStateOf(2)
    private var openCount = 0
    private var dismissCount = 0
    private val clicked = mutableListOf<String>()
    private lateinit var tracker: OverlayTracker
    private lateinit var inputModeManager: InputModeManager
    private var rowColor = 0
    private var cardColor = 0
    private lateinit var view: View

    private fun tx(id: String) =
        Transaction(
            id = id,
            amount = 1_000,
            feeAmount = 0,
            type = TransactionType.EXPENSE,
            adjustmentDirection = null,
            accountId = "acc",
            toAccountId = null,
            timestamp = 0,
            deletedAt = null,
            createdAt = 0,
            updatedAt = 0,
        )

    private fun items() =
        List(itemCount) { index ->
            val label = "Item $index"
            FinoteMenuItem(
                iconRes = R.drawable.ic_edit,
                label = label,
                onClick = {
                    clicked += label
                    isMenuVisible = false
                },
                isDestructive = index == itemCount - 1,
            )
        }

    private fun open(menuSource: MenuSource) {
        openCount++
        source = menuSource
        isMenuVisible = true
    }

    private fun show(
        hasLongClick: Boolean = true,
        isPreview: Boolean = false,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalInspectionMode provides isPreview) {
                FinoteTheme {
                    rowColor =
                        FinoteTheme.colors.expense.color
                            .toArgb()
                    cardColor = FinoteTheme.colors.card.toArgb()
                    view = LocalView.current
                    inputModeManager = LocalInputModeManager.current
                    FinoteModalHost {
                        tracker = checkNotNull(LocalOverlayTracker.current)
                        Column {
                            BasicTextField(value = "", onValueChange = {}, modifier = Modifier.testTag("field"))
                            val more = rememberMenuSource(label = "More", isLiftable = false)
                            FinoteIconButton(
                                iconRes = R.drawable.ic_more_vert,
                                contentDescription = "More",
                                onClick = { open(more) },
                                modifier = Modifier.align(Alignment.End).menuSource(more).testTag("more"),
                            )
                            LazyColumn {
                                val days = listOf(TransactionDay(today, -3_000, ids.map(::tx)))
                                transactionDays(days, today, showNet = false) { transaction ->
                                    TransactionRow(
                                        title = transaction.id,
                                        subtitle = "Cash",
                                        amount = transaction.amount,
                                        kind = MoneyKind.Expense,
                                        iconRes = R.drawable.ic_restaurant,
                                        colorArgb = rowColor,
                                        onClick = { clicked += transaction.id },
                                        onLongClick = if (hasLongClick) ::open else null,
                                    )
                                }
                            }
                        }
                        if (isMenuComposed) {
                            FinoteContextMenu(
                                isVisible = isMenuVisible,
                                source = source,
                                items = items(),
                                onDismiss = {
                                    dismissCount++
                                    isMenuVisible = false
                                },
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun openOn(id: String) {
        rule.onNodeWithText(id).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    private fun menu() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))

    private fun advanceFrames(count: Int) {
        Snapshot.sendApplyNotifications()
        repeat(count) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun rowPosition(id: String): IntOffset =
        rule
            .onNodeWithText(id)
            .fetchSemanticsNode()
            .positionInWindow
            .round()

    @Test
    fun `lifting the finger on an item picks nothing`() {
        show()
        val row =
            rule
                .onNodeWithText("A")
                .fetchSemanticsNode()
                .boundsInRoot.center
        rule.onRoot().performTouchInput { down(row) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        val item =
            rule
                .onNodeWithText("Item 0")
                .fetchSemanticsNode()
                .boundsInRoot.center

        rule.onRoot().performTouchInput {
            moveTo(item)
            up()
        }
        rule.waitForIdle()

        assertEquals(1, openCount)
        assertEquals(emptyList<String>(), clicked)
        assertEquals(0, dismissCount)
        menu().assertExists()
    }

    @Test
    fun `a row without a long click opens on release`() {
        show(hasLongClick = false)

        openOn("A")

        assertEquals(listOf("A"), clicked)
        rule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `an item runs once and is a button`() {
        show()
        openOn("A")
        val item = rule.onNodeWithText("Item 0")
        item.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        item.assertHeightIsAtLeast(48.dp)
        rule.mainClock.autoAdvance = false

        item.performClick()
        advanceFrames(2)
        item.performClick()

        assertEquals(listOf("Item 0"), clicked)
    }

    @Test
    fun `back and a tap outside each dismiss`() {
        show()
        openOn("A")

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertEquals(1, dismissCount)
        rule.onNode(isDialog()).assertDoesNotExist()

        openOn("A")
        rule.onRoot().performTouchInput { click(Offset(width - 2f, height - 2f)) }
        rule.waitForIdle()

        assertEquals(2, dismissCount)
        assertEquals(emptyList<String>(), clicked)
    }

    @Test
    fun `a closed menu soon gives the page back`() {
        show()
        val row =
            rule
                .onNodeWithText("A")
                .fetchSemanticsNode()
                .boundsInRoot.center
        openOn("B")
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { click(Offset(width - 2f, height - 2f)) }
        assertEquals(1, dismissCount)
        val start = rule.mainClock.currentTime

        while (clicked.isEmpty() && rule.mainClock.currentTime - start < 1_000) {
            advanceFrames(1)
            rule.onRoot().performTouchInput { click(row) }
        }

        val blockedMillis = rule.mainClock.currentTime - start
        assertTrue("taps were lost for $blockedMillis ms", blockedMillis <= 300)
    }

    @Test
    fun `content behind is hidden from accessibility while open`() {
        show()
        openOn("A")
        val content = rule.onNodeWithTag(MODAL_HOST_CONTENT_TAG, useUnmergedTree = true)

        content.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))

        isMenuVisible = false
        rule.waitForIdle()
        content.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun `the menu closes when its row leaves the day`() {
        show()
        openOn("A")

        ids = listOf("B", "C")
        rule.waitForIdle()

        assertEquals(1, dismissCount)
    }

    @Test
    fun `a row booked above does not change the lifted row`() {
        show()
        openOn("A")
        val before = rowPosition("A")

        ids = listOf("N", "A", "B", "C")
        rule.waitForIdle()

        val opened = checkNotNull(source)
        assertEquals("A", opened.label)
        assertTrue("A moves down", rowPosition("A").y > before.y)
        assertEquals(rowPosition("A"), opened.bounds.topLeft)
        assertEquals(opened.bounds.topLeft, liftedPosition())
        assertEquals(0, dismissCount)
    }

    private fun liftedPosition(): IntOffset =
        rule
            .onNodeWithTag(MENU_LIFTED_ROW_TAG)
            .fetchSemanticsNode()
            .positionInWindow
            .round()

    private fun dispatchSideBars(px: Int) {
        rule.runOnUiThread {
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(px, 0, px, 0))
                    .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()
    }

    // Landscape with 3-button navigation puts a bar at a side.
    @Test
    fun `the menu stays lg inside the side bars`() {
        show()
        val bar = with(rule.density) { 48.dp.roundToPx() }
        val lg = with(rule.density) { 16.dp.roundToPx() }

        rule.onNodeWithTag("more").performClick()
        rule.waitForIdle()
        dispatchSideBars(bar)

        val width = view.width.toFloat()
        assertTrue("right of ${menu().fetchSemanticsNode().boundsInRoot}", menuBounds().right <= width - bar - lg)
        isMenuVisible = false
        rule.waitForIdle()

        openOn("A")
        dispatchSideBars(bar)

        assertTrue("left of ${menuBounds()}", menuBounds().left >= bar + lg)
    }

    private fun menuBounds() = menu().fetchSemanticsNode().boundsInRoot

    private fun screenshot(): Bitmap {
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { content.draw(Canvas(bitmap)) }
        return bitmap
    }

    // A pixel in the row's start padding, where only the surface under the row shows.
    private fun paddingPixel(bounds: IntRect): Int {
        val origin = IntArray(2).also(rule.activity.findViewById<View>(android.R.id.content)::getLocationInWindow)
        return screenshot().getPixel(bounds.left + 4 - origin[0], bounds.center.y - origin[1])
    }

    @Test
    fun `no empty card stays when the row leaves`() {
        show()
        openOn("A")
        val bounds = checkNotNull(source).bounds
        assertEquals("the lifted card", cardColor, paddingPixel(bounds))
        rule.mainClock.autoAdvance = false

        ids = listOf("B", "C")
        advanceFrames(4)

        rule.onNodeWithTag(MENU_LIFTED_ROW_TAG).assertExists()
        assertNotEquals("an empty card is drawn over the page", cardColor, paddingPixel(bounds))
    }

    // Twenty items fill the screen, so the row has to move up.
    @Test
    fun `a row that moves slides from its own place`() {
        itemCount = 20
        show()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("A").performSemanticsAction(SemanticsActions.OnLongClick)
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeUntil { tracker.menuBlur > 0.2f }
        val progress = tracker.menuBlur
        val early = liftedPosition().y
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val start = checkNotNull(source).bounds.top
        val end = liftedPosition().y

        assertTrue("still entering", progress < 0.8f)
        assertTrue("the row moves", end < start)
        assertEquals(start + (end - start) * progress, early.toFloat(), 2f)
    }

    @Test
    fun `another source keeps the page blurred`() {
        show()
        openOn("B")
        val other = checkNotNull(source)
        isMenuVisible = false
        rule.waitForIdle()
        openOn("A")
        rule.mainClock.autoAdvance = false

        source = other
        advanceFrames(1)

        assertEquals(1f, tracker.menuBlur)
    }

    // A software canvas draws what the layer holds, so this sees the row's own icon tile in the lifted copy.
    @Test
    fun `the lifted row is the row's own drawing`() {
        show()
        openOn("C")
        ids = listOf("C")
        rule.waitForIdle()
        val opened = checkNotNull(source)

        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { content.draw(Canvas(bitmap)) }
        val origin = IntArray(2).also(content::getLocationInWindow)
        val top = opened.bounds.top - origin[1]
        val row =
            IntArray(opened.bounds.width * opened.bounds.height).also {
                bitmap.getPixels(
                    it,
                    0,
                    opened.bounds.width,
                    opened.bounds.left - origin[0],
                    top,
                    opened.bounds.width,
                    opened.bounds.height,
                )
            }

        // The page behind is under the 60% scrim, so only the lifted copy holds the icon's full color.
        assertTrue("no pixel of the icon color in the lifted row", rowColor in row)
    }

    @Test
    fun `the keyboard field is not focused again after the menu`() {
        show()
        val field = rule.onNodeWithTag("field")
        field.performClick()
        field.assertIsFocused()

        openOn("A")
        isMenuVisible = false
        rule.waitForIdle()

        field.assertIsNotFocused()
    }

    @Test
    fun `the first item takes focus`() {
        show()
        rule.runOnUiThread { inputModeManager.requestInputMode(InputMode.Keyboard) }
        rule.waitForIdle()
        assertEquals(InputMode.Keyboard, inputModeManager.inputMode)

        // Through the semantics action, as a keyboard does it: a touch would put the window back in touch mode.
        rule.onNodeWithText("A").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()

        rule.onNodeWithText("Item 0").assertIsFocused()
    }

    @Test
    fun `the blur is gone after every way out`() {
        show()

        openOn("A")
        assertEquals(1f, tracker.menuBlur)
        isMenuVisible = false
        rule.waitForIdle()
        assertEquals("after a dismiss", 0f, tracker.menuBlur)

        rule.mainClock.autoAdvance = false
        isMenuVisible = true
        Snapshot.sendApplyNotifications()
        rule.mainClock.advanceTimeUntil { tracker.menuBlur > 0f }
        assertTrue("still entering", tracker.menuBlur < 1f)
        isMenuVisible = false
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals("after a dismiss during enter", 0f, tracker.menuBlur)

        openOn("A")
        ids = listOf("B", "C")
        rule.waitForIdle()
        assertEquals("after the source left", 0f, tracker.menuBlur)

        openOn("B")
        assertEquals(1f, tracker.menuBlur)
        isMenuComposed = false
        rule.waitForIdle()
        assertEquals("after the menu left the composition", 0f, tracker.menuBlur)
    }

    @Test
    fun `a source that is not liftable keeps the page sharp`() {
        show()

        rule.onNodeWithTag("more").performClick()
        rule.waitForIdle()

        menu().assertIsDisplayed()
        assertEquals(0f, tracker.menuBlur)
        rule.onNodeWithTag(MENU_LIFTED_ROW_TAG).assertDoesNotExist()
    }

    @Test
    fun `no source draws nothing`() {
        isMenuVisible = true
        show()

        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(0, dismissCount)
    }

    @Test
    fun `a menu taller than the window scrolls to its last item`() {
        itemCount = 20
        show()
        openOn("A")
        val last = rule.onNodeWithText("Item 19")
        last.assertIsNotDisplayed()

        last.performScrollTo().performClick()

        assertEquals(listOf("Item 19"), clicked)
    }

    @Test
    fun `the source is announced`() {
        show()

        openOn("B")

        menu().assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "B"))
    }

    @Test
    fun `the row announces its long press`() {
        show()

        val longClick = rule.onNodeWithText("A").fetchSemanticsNode().config[SemanticsActions.OnLongClick]

        assertEquals(rule.activity.getString(R.string.menu_open), longClick.label)
    }

    // Screenshot tests have no second window: the menu draws inline, over a row already recorded.
    @Test
    fun `a preview draws the menu and the lifted row inline`() {
        show(isPreview = true)

        openOn("B")

        rule.onNodeWithText("Item 0").assertIsDisplayed()
        assertEquals(rowPosition("B"), liftedPosition())
    }
}
