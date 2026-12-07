package io.github.toanhp123.finote.ui.common.component

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertTrue

/**
 * The text layout of the one node that shows [text].
 * With `autoSize` this is the layout of the largest size the text tried, not of the size it settled on,
 * so its `hasVisualOverflow` is not a verdict on the shrunk text: assert lines and breaks, not overflow.
 */
fun ComposeContentTestRule.textLayout(
    text: String,
    useUnmergedTree: Boolean = false,
): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    onNodeWithText(text, useUnmergedTree = useUnmergedTree)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsActions.GetTextLayoutResult)
        ?.action
        ?.invoke(results)
    return results.single()
}

/** Every line break of [text] falls on a space. */
fun ComposeContentTestRule.assertNoMidWordBreak(
    text: String,
    useUnmergedTree: Boolean = false,
) {
    val layout = textLayout(text, useUnmergedTree)
    for (line in 0 until layout.lineCount - 1) {
        val end = layout.getLineEnd(line, visibleEnd = false)
        assertTrue("'$text' breaks inside a word at line $line", layout.layoutInput.text.text[end - 1] == ' ')
    }
}
