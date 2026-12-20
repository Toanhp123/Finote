package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.theme.FinoteSizes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteFabTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(
        fontScale: Float = 1f,
        width: Dp = 360.dp,
        onClick: () -> Unit = {},
    ) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
            FinoteTheme {
                Box(Modifier.width(width)) {
                    FinoteFab(text = LABEL, iconRes = R.drawable.ic_add, onClick = onClick)
                }
            }
        }
    }

    @Test
    fun `height is at least fabHeight`() {
        show()

        rule.onNodeWithText(LABEL).assertHeightIsAtLeast(FinoteSizes().fabHeight)
    }

    @Test
    fun `click calls onClick`() {
        var clicks = 0
        show(onClick = { clicks++ })

        rule.onNodeWithText(LABEL).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `one button node with the text`() {
        show()

        rule
            .onAllNodes(hasText(LABEL) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertCountEquals(1)
        rule.onNodeWithText(LABEL).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        rule.onAllNodes(hasText(LABEL), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `at font 2 the text is not cut`() {
        show(fontScale = 2f, width = 200.dp)

        assertFalse(rule.textLayout(LABEL, useUnmergedTree = true).hasVisualOverflow)
    }

    private companion object {
        const val LABEL = "Ghi chi tiêu"
    }
}
