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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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
}

private const val ROWS = 60
