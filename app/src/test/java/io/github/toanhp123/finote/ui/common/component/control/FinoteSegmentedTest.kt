package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.assertNoMidWordBreak
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteSegmentedTest {
    @get:Rule
    val rule = createComposeRule()

    private val options = listOf("Chi", "Thu", "Chuyển khoản")

    private fun showSegmented(
        options: List<String> = this.options,
        fontScale: Float = 2f,
    ) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                FinoteTheme {
                    var selected by remember { mutableStateOf(options.first()) }
                    Box(Modifier.width(264.dp)) {
                        FinoteSegmented(
                            options = options,
                            selected = selected,
                            onSelect = { selected = it },
                            label = { it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `segmented label never breaks inside a word`() {
        showSegmented()

        options.forEach { rule.assertNoMidWordBreak(it) }
    }

    @Test
    fun `one-word segmented label shrinks to one line`() {
        showSegmented(listOf("Expense", "Income", "Transfer"))

        listOf("Expense", "Income", "Transfer").forEach {
            assertEquals(it, 1, rule.textLayout(it).lineCount)
        }
    }

    @Test
    fun `multi-word label wraps at the space`() {
        showSegmented(listOf("Chi", "Thu", "Chuyển khoản"))

        rule.assertNoMidWordBreak("Chuyển khoản")
    }

    @Test
    fun `selected option is announced as selected`() {
        showSegmented(fontScale = 1f)

        rule.onNodeWithText("Thu").performClick()

        rule.onNodeWithText("Thu").assertIsSelected()
    }
}
