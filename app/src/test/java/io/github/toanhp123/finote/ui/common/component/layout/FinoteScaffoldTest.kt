package io.github.toanhp123.finote.ui.common.component.layout

import android.view.View
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteScaffoldTest {
    @get:Rule
    val rule = createComposeRule()

    // Overview scrolled to its last block, then a tap pushes a page: the bar leaves while Overview fades out.
    @Test
    fun `a tab list scrolled to its end does not move when the bar leaves`() {
        var isBarVisible by mutableStateOf(true)
        val list = LazyListState()
        rule.setContent {
            FinoteTheme {
                FinoteScaffold(
                    bottomBar = { FinoteNavBar(items = previewNavItems(), selectedIndex = 0, onSelect = {}) },
                    isBottomBarVisible = isBarVisible,
                ) { padding ->
                    LazyColumn(state = list, contentPadding = padding.bar) {
                        items(ROWS) { Text("Row $it", Modifier.fillMaxWidth().height(48.dp)) }
                    }
                }
            }
        }
        rule.runOnIdle { runBlocking { list.scrollToItem(ROWS - 1) } }
        rule.waitForIdle()
        val before = rule.onNodeWithText("Row ${ROWS - 1}").getBoundsInRoot().top

        isBarVisible = false
        rule.waitForIdle()

        assertEquals(before, rule.onNodeWithText("Row ${ROWS - 1}").getBoundsInRoot().top)
    }

    // The insets are dispatched by hand: Robolectric reports no navigation bar, which would hide a dropped inset.
    @Test
    fun `list padding adds sm above and below`() {
        val systemBar = 24.dp
        var list: PaddingValues? = null
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
                FinoteScaffold { padding -> list = padding.list }
            }
        }
        rule.runOnUiThread {
            val px = (systemBar.value * view.resources.displayMetrics.density).toInt()
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px))
                    .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()

        val shown = list!!
        assertEquals(8.dp, shown.calculateTopPadding())
        assertEquals(32.dp, shown.calculateBottomPadding())
    }

    // The reserve is the card's height and an `md` above and below it, so the last row stops `md` short of the card.
    @Test
    fun `a snackbar grows bar and list, leaves page unchanged, and none is left when it is gone`() {
        lateinit var padding: ScaffoldPadding
        var gaps = SnackbarGaps(0.dp, 0.dp)
        lateinit var snackbar: FinoteSnackbarState
        lateinit var scope: CoroutineScope
        rule.setContent {
            FinoteTheme {
                gaps = SnackbarGaps(FinoteTheme.spacing.sm, FinoteTheme.spacing.md)
                snackbar = rememberFinoteSnackbarState()
                scope = rememberCoroutineScope()
                FinoteScaffold(snackbarState = snackbar) { padding = it }
            }
        }
        val before = padding.bottoms()

        val job = scope.launch { snackbar.show("Message", "Retry") }
        rule.waitForIdle()
        // The action is the tallest part of the card; the card pads it `sm` above and below.
        val card = rule.onNodeWithText("Retry").getBoundsInRoot().height + gaps.card * 2
        val reserve = card + gaps.margin * 2
        val shown = padding.bottoms()

        // A form frames its footer with `page`, so it must not move while a snackbar shows.
        assertEquals(before.page, shown.page)
        assertEquals(before.bar.value + reserve.value, shown.bar.value, 0.5f)
        assertEquals(before.list.value + reserve.value, shown.list.value, 0.5f)

        job.cancel()
        rule.waitForIdle()

        assertEquals(before, padding.bottoms())
    }

    // The keyboard covers the bottom of the frame, so the card sits above the larger of the keyboard and the page.
    @Test
    fun `a snackbar rises above the keyboard`() {
        val keyboard = 300.dp
        lateinit var snackbar: FinoteSnackbarState
        lateinit var scope: CoroutineScope
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FinoteTheme {
                snackbar = rememberFinoteSnackbarState()
                scope = rememberCoroutineScope()
                FinoteScaffold(snackbarState = snackbar) {}
            }
        }
        scope.launch { snackbar.show("Message", "Retry") }
        rule.waitForIdle()
        val closed = rule.onNodeWithText("Retry").getBoundsInRoot().bottom

        rule.runOnUiThread {
            val px = (keyboard.value * view.resources.displayMetrics.density).toInt()
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px))
                    .setVisible(WindowInsetsCompat.Type.ime(), true)
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()

        assertEquals(
            (closed - keyboard).value,
            rule
                .onNodeWithText("Retry")
                .getBoundsInRoot()
                .bottom.value,
            0.5f,
        )
    }
}

private data class SnackbarGaps(
    val card: Dp,
    val margin: Dp,
)

private data class Bottoms(
    val bar: Dp,
    val page: Dp,
    val list: Dp,
)

private fun ScaffoldPadding.bottoms() =
    Bottoms(bar.calculateBottomPadding(), page.calculateBottomPadding(), list.calculateBottomPadding())

private const val ROWS = 60
