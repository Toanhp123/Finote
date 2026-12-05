package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ReorderHandleTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `a merged row offers only the moves that exist`() {
        rule.setContent {
            FinoteTheme(dynamicColor = false) {
                val listState = rememberLazyListState()
                val reorderState = rememberReorderableLazyListState(listState) { _, _ -> }
                LazyColumn(state = listState) {
                    item(key = "row") {
                        ReorderableItem(reorderState, key = "row") {
                            Row(Modifier.semantics(mergeDescendants = true) {}) {
                                Text("Food")
                                ReorderHandle(title = "Food", onMoveUp = null, onMoveDown = {})
                            }
                        }
                    }
                }
            }
        }

        val labels =
            rule
                .onNodeWithText("Food")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
                .map { it.label }

        assertEquals(listOf("Move down"), labels)
    }
}
