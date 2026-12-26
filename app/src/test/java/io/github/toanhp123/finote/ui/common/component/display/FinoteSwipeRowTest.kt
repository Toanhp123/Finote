package io.github.toanhp123.finote.ui.common.component.display

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The gesture of [FinoteSwipeRow], driven through [TransactionRow] as the lists use it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteSwipeRowTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val swipes = mutableListOf<RowSwipe>()
    private var onSwipe: (RowSwipe) -> Unit by mutableStateOf({ swipes += it })
    private var isSwipeable by mutableStateOf(true)
    private var ids by mutableStateOf(listOf(FOOD))
    private var amount by mutableLongStateOf(45_000)
    private var tapCount = 0
    private var longPressCount = 0
    private var thresholdHaptics = 0
    private var expenseColor = 0
    private var cardColor = 0

    private val haptics =
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (hapticFeedbackType == HapticFeedbackType.GestureThresholdActivate) thresholdHaptics++
            }
        }

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                FinoteTheme {
                    expenseColor =
                        FinoteTheme.colors.expense.color
                            .toArgb()
                    cardColor = FinoteTheme.colors.card.toArgb()
                    FinoteCard(contentPadding = FinoteTheme.spacing.none) {
                        ids.forEach { id -> key(id) { Row(id) } }
                    }
                }
            }
        }
    }

    @Composable
    private fun Row(id: String) {
        TransactionRow(
            title = id,
            subtitle = "Cash",
            amount = amount,
            kind = MoneyKind.Expense,
            iconRes = R.drawable.ic_restaurant,
            colorArgb = 0,
            modifier = Modifier.testTag(id),
            onClick = { tapCount++ },
            onLongClick = { longPressCount++ },
            onSwipe = if (isSwipeable) onSwipe else null,
        )
    }

    private fun left(id: String = FOOD) =
        rule
            .onNodeWithTag(id)
            .fetchSemanticsNode()
            .positionInRoot.x

    private fun center(id: String = FOOD) =
        rule
            .onNodeWithTag(id)
            .fetchSemanticsNode()
            .boundsInRoot.center

    private fun width() =
        rule
            .onRoot()
            .fetchSemanticsNode()
            .size.width
            .toFloat()

    // The gestures go to the root: the row moves under the finger, and a node's own coordinates would move with it.

    /** Puts a finger on the row and moves it by each share of the row's width. The finger stays down. */
    private fun drag(
        vararg shares: Float,
        from: Offset = center(),
    ) {
        val width = width()
        rule.onRoot().performTouchInput {
            down(from)
            shares.forEach { moveBy(Offset(it * width, 0f)) }
        }
        rule.waitForIdle()
    }

    private fun move(share: Float) {
        val width = width()
        rule.onRoot().performTouchInput { moveBy(Offset(share * width, 0f)) }
        rule.waitForIdle()
    }

    private fun lift() {
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
    }

    private fun swipe(share: Float = -0.6f) {
        drag(share)
        lift()
    }

    private fun holdDown() {
        val at = center()
        rule.onRoot().performTouchInput { down(at) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    private fun pixel(
        x: Float,
        y: Float,
    ): Int {
        // captureToImage returns a flat placeholder under Robolectric, so draw the content view into a bitmap.
        val content = rule.activity.findViewById<View>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bitmap))
        return bitmap.getPixel(x.toInt(), y.toInt())
    }

    @Test
    fun `lifting past the threshold swipes once`() {
        show()

        swipe(-0.45f)

        assertEquals(1, swipes.size)
        assertEquals("the row slid out", -width(), left(), 1f)
    }

    @Test
    fun `lifting before the threshold does nothing`() {
        show()
        val from = center()
        val move = -0.35f * width()

        // Down, move and up in one frame: the row must still find its way back.
        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(move, 0f))
            up()
        }
        rule.waitForIdle()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `a short fast flick does nothing`() {
        show()
        val from = center()

        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(-60f, 0f), delayMillis = 1)
            up()
        }
        rule.waitForIdle()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `coming back before the lift does nothing`() {
        show()

        drag(-0.6f)
        assertTrue("the row follows the finger", left() < -0.4f * width())
        move(0.4f)
        lift()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `the wrong direction does not move the row`() {
        show()

        drag(0.6f, from = Offset(20f, center().y))
        assertEquals(0f, left(), 0f)
        lift()

        assertEquals(0, swipes.size)
        assertEquals(0, tapCount)
    }

    @Test
    fun `a cancelled touch past the threshold does nothing`() {
        show()
        drag(-0.6f)

        rule.onRoot().performTouchInput { cancel() }
        rule.waitForIdle()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `a vertical drag scrolls the list and does not swipe`() {
        val list = LazyListState()
        rule.setContent {
            FinoteTheme {
                LazyColumn(state = list) {
                    items(30) { Row("row $it") }
                }
            }
        }
        val from = center("row 4")

        rule.onRoot().performTouchInput {
            down(from)
            repeat(10) { moveBy(Offset(-5f, -20f)) }
            up()
        }
        rule.waitForIdle()

        assertTrue("the list scrolled", list.firstVisibleItemIndex > 0)
        assertEquals(0, swipes.size)
    }

    @Test
    fun `a mostly vertical drag in one big move does not swipe`() {
        val list = LazyListState()
        rule.setContent {
            FinoteTheme {
                LazyColumn(state = list) {
                    items(30) { Row("row $it") }
                }
            }
        }
        val from = center("row 6")

        // A fast fling can pass both slops in one event: the longer way is what the finger meant.
        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(-200f, -300f))
            up()
        }
        rule.waitForIdle()

        assertTrue("the list scrolled", list.firstVisibleItemIndex > 0)
        assertEquals(0, swipes.size)
    }

    @Test
    fun `a drag the list has taken cannot turn into a swipe`() {
        val list = LazyListState()
        rule.setContent {
            FinoteTheme {
                LazyColumn(state = list) {
                    items(30) { Row("row $it") }
                }
            }
        }
        val from = center("row 6")

        // The finger goes down the list, then turns. The row has moved with the list, so seen from the row the
        // finger has gone mostly sideways.
        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(-20f, -100f))
        }
        rule.waitForIdle()
        assertTrue("the list took the drag", list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
        rule.onRoot().performTouchInput {
            moveBy(Offset(-170f, -120f))
            up()
        }
        rule.waitForIdle()

        assertEquals(0, swipes.size)
    }

    @Test
    fun `a second finger cannot take over before the drag starts`() {
        show()
        val from = center()
        val move = -0.6f * width()

        rule.onRoot().performTouchInput {
            down(0, from)
            down(1, from)
            up(0)
            moveBy(1, Offset(move, 0f))
            up(1)
        }
        rule.waitForIdle()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `a finger that catches a row sliding back keeps its first move`() {
        show()
        val from = center()
        val width = width()
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(-0.35f * width, 0f))
            up()
        }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val slidingAt = left()
        assertTrue("the row is on its way back, at $slidingAt", slidingAt < -20f && slidingAt > -0.32f * width)

        rule.onRoot().performTouchInput {
            down(from)
            // No time passes: the claim lands on the offset just read.
            moveBy(Offset(-50f, 0f), delayMillis = 0)
        }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()

        // The move past the slop: less than 50, more than 30.
        assertEquals(slidingAt - 40f, left(), 10f)
    }

    @Test
    fun `a tap and a long press still work`() {
        show()

        rule.onNodeWithTag(FOOD).performClick()
        rule.onNodeWithTag(FOOD).performTouchInput { longClick() }
        rule.waitForIdle()

        assertEquals(1, tapCount)
        assertEquals(1, longPressCount)
        assertEquals(0, swipes.size)
    }

    @Test
    fun `a long press then a drag past the threshold deletes nothing`() {
        show()
        holdDown()
        assertEquals("the long press fired", 1, longPressCount)

        move(-0.6f)
        assertEquals(0f, left(), 0f)
        lift()

        assertEquals(0, swipes.size)
    }

    @Test
    fun `a touch marked as a long press cannot swipe, even when nothing consumed its moves`() {
        var scope: SwipeRowScope? = null
        rule.setContent {
            FinoteTheme {
                FinoteSwipeRow(onSwipe = onSwipe) {
                    scope = this
                    FinoteListRow(title = FOOD, modifier = rowModifier.testTag(FOOD))
                }
            }
        }
        val at = center()
        rule.onRoot().performTouchInput { down(at) }

        rule.runOnUiThread { requireNotNull(scope).onLongPressed() }
        move(-0.6f)
        assertEquals(0f, left(), 0f)
        lift()

        assertEquals(0, swipes.size)
    }

    @Test
    fun `a drag after an earlier long press swipes`() {
        show()
        holdDown()
        lift()

        swipe()

        assertEquals(1, swipes.size)
    }

    @Test
    fun `each pass of the threshold vibrates`() {
        show()

        drag(-0.6f, 0.4f, -0.4f)

        assertEquals(2, thresholdHaptics)
    }

    @Test
    fun `a returned row is back and can be swiped again`() {
        show()
        swipe()

        swipes.single().outcome = RowSwipe.Outcome.RETURNED
        rule.waitForIdle()
        assertEquals(0f, left(), 0f)
        swipe()

        assertEquals(2, swipes.size)
        assertNotSame("a new swipe makes a new one", swipes[0], swipes[1])
    }

    @Test
    fun `a row returned by the callback itself is at rest and can be swiped again`() {
        onSwipe = {
            swipes += it
            it.outcome = RowSwipe.Outcome.RETURNED
        }
        show()

        swipe()
        assertEquals(0f, left(), 0f)
        rule.onNodeWithTag(FOOD).assertHasClickAction()
        swipe()

        assertEquals(2, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `a row returned while it slides out is at rest and can be swiped again`() {
        show()
        val from = center()
        val width = width()
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput {
            down(from)
            moveBy(Offset(-0.6f * width, 0f))
            up()
        }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("the row is still sliding out", left() > -width + 1f)

        swipes.single().outcome = RowSwipe.Outcome.RETURNED
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(0f, left(), 0f)
        rule.onNodeWithTag(FOOD).assertHasClickAction()
        swipe()
        assertEquals(2, swipes.size)
    }

    @Test
    fun `a row that is out takes no tap and no drag`() {
        show()
        val at = center()
        swipe()

        rule.onNodeWithTag(FOOD).assertHasNoClickAction()
        rule.onRoot().performTouchInput {
            down(at)
            up()
        }
        drag(-0.6f, from = at)
        lift()

        assertEquals(0, tapCount)
        assertEquals(1, swipes.size)
        assertEquals(-width(), left(), 1f)
    }

    @Test
    fun `a deleted row shows no red surface`() {
        show()
        val at = center()
        swipe()
        assertEquals("red while the answer is pending", expenseColor, pixel(at.x, at.y))

        swipes.single().outcome = RowSwipe.Outcome.DELETED
        rule.waitForIdle()

        assertEquals(cardColor, pixel(at.x, at.y))
    }

    @Test
    fun `a row composed anew is not out`() {
        show()
        swipe()

        ids = emptyList()
        rule.waitForIdle()
        ids = listOf(FOOD)
        rule.waitForIdle()

        assertEquals(0f, left(), 0f)
        swipe()
        assertEquals(2, swipes.size)
    }

    @Test
    fun `a list update in mid-drag leaves the lift to decide`() {
        show()
        drag(-0.6f)
        val at = left()
        val later = mutableListOf<RowSwipe>()

        amount = 46_000
        onSwipe = { later += it }
        rule.waitForIdle()
        assertEquals(at, left(), 0f)
        lift()

        assertEquals(0, swipes.size)
        assertEquals("the callback of the list as it is now", 1, later.size)
    }

    @Test
    fun `losing the swipe in mid-drag returns the row`() {
        show()
        drag(-0.6f)

        isSwipeable = false
        rule.waitForIdle()
        assertEquals(0f, left(), 0f)
        move(-0.1f)
        lift()

        assertEquals(0, swipes.size)
        assertEquals(0f, left(), 0f)
    }

    @Test
    fun `the next row under the finger does not move`() {
        ids = listOf(FOOD, RENT)
        show()
        drag(-0.2f)

        ids = listOf(RENT)
        rule.waitForIdle()
        move(-0.6f)
        assertEquals(0f, left(RENT), 0f)
        lift()

        assertEquals(0, swipes.size)
    }

    @Test
    fun `a row less than half a pixel from rest shows no action color`() {
        var offset by mutableFloatStateOf(0f)
        rule.setContent {
            FinoteTheme {
                cardColor = FinoteTheme.colors.card.toArgb()
                FinoteCard(contentPadding = FinoteTheme.spacing.none) {
                    SwipeRowLayout(offset = { offset }, isPastThreshold = false) {
                        Spacer(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget).testTag(FOOD))
                    }
                }
            }
        }
        val at = center()

        // The end of the way back: the row is drawn at 0 while its offset is not 0 yet.
        listOf(-0.4f, 0.4f).forEach {
            offset = it
            rule.waitForIdle()
            assertEquals("offset $it", cardColor, pixel(at.x, at.y))
        }
    }

    private companion object {
        const val FOOD = "Food"
        const val RENT = "Rent"
    }
}
