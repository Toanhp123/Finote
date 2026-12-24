package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.textLayout
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FinoteListRowTest {
    // NATIVE graphics gives real text widths; the 340dp box fits trailing inline at scale 1 but not at scale 2.
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `a long title at font scale 2 pushes trailing below`() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                FinoteTheme {
                    Box(Modifier.width(340.dp)) {
                        FinoteListRow(
                            title = "Transportation",
                            leading = { Box(Modifier.size(36.dp)) },
                            trailing = { Text("₫2,000,000", Modifier.testTag("trailing")) },
                        )
                    }
                }
            }
        }

        val titleBottom = rule.onNodeWithText("Transportation").getUnclippedBoundsInRoot().bottom
        val trailingTop = rule.onNodeWithTag("trailing").getUnclippedBoundsInRoot().top
        assertTrue("trailing top $trailingTop must be below title bottom $titleBottom", trailingTop >= titleBottom)
    }

    private fun showInSection(content: @Composable () -> Unit) {
        rule.setContent {
            FinoteTheme {
                Box(Modifier.width(300.dp).testTag("box")) { FinoteSection(title = "Section") { content() } }
            }
        }
    }

    @Test
    fun `a clickable row in a section spans the card width`() {
        showInSection { FinoteListRow(title = "Title", modifier = Modifier.testTag("row"), onClick = {}) }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertEquals(box.left, row.left)
        assertEquals(box.width, row.width)
    }

    @Test
    fun `indent moves the title but not the click area`() {
        val indent = 16.dp
        var md = 0.dp
        showInSection {
            md = FinoteTheme.spacing.md
            FinoteListRow(title = "Title", modifier = Modifier.testTag("row"), onClick = {}, indent = indent)
        }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val title = rule.onNodeWithText("Title", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(box.left, row.left)
        assertEquals(box.left + md + indent, title.left)
    }

    // A row that breaks out of side padding gets `endIndent` too, so the trailing content keeps the text's margin.
    @Test
    fun `endIndent moves the trailing content in but not the click area`() {
        val endIndent = 4.dp
        var md = 0.dp
        showInSection {
            md = FinoteTheme.spacing.md
            FinoteListRow(
                title = "Title",
                modifier = Modifier.testTag("row"),
                trailing = { Box(Modifier.size(20.dp).testTag("trailing")) },
                onClick = {},
                endIndent = endIndent,
            )
        }

        val box = rule.onNodeWithTag("box").getUnclippedBoundsInRoot()
        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val trailing = rule.onNodeWithTag("trailing", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(box.right, row.right)
        assertEquals(box.right - md - endIndent, trailing.right)
    }

    @Test
    fun `subtitle wraps instead of ellipsizing`() {
        val long = "A long subtitle that cannot fit on one line at twice the font size"
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                FinoteTheme {
                    Box(Modifier.width(300.dp)) {
                        Column {
                            FinoteListRow(title = "Title", subtitle = "Short")
                            FinoteListRow(title = "Title", subtitle = long)
                        }
                    }
                }
            }
        }

        val oneLine: Dp = rule.onNodeWithText("Short").getUnclippedBoundsInRoot().height
        val wrapped: Dp = rule.onNodeWithText(long).getUnclippedBoundsInRoot().height
        assertTrue("wrapped height $wrapped must exceed one line $oneLine", wrapped > oneLine)
    }

    @Test
    fun `subtitleMaxLines cuts a long subtitle to that many lines`() {
        val long = "A long subtitle that cannot fit on one line at twice the font size"
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                FinoteTheme {
                    Box(Modifier.width(300.dp)) {
                        Column {
                            FinoteListRow(title = "T", subtitle = long, modifier = Modifier.testTag("full"))
                            FinoteListRow(
                                title = "T",
                                subtitle = long,
                                subtitleMaxLines = 1,
                                modifier = Modifier.testTag("limited"),
                            )
                        }
                    }
                }
            }
        }

        val full = rule.onNodeWithTag("full").getUnclippedBoundsInRoot().height
        val limited = rule.onNodeWithTag("limited").getUnclippedBoundsInRoot().height
        assertTrue("limited height $limited must be under full height $full", limited < full)
    }

    // The 48dp box of an icon button sits in the row's md padding: the row is not 72dp, and the button keeps its size.
    @Test
    fun `a trailing touch target fits the row padding and keeps its 48dp`() {
        var target = 0.dp
        var md = 0.dp
        showInSection {
            target = FinoteTheme.sizes.touchTarget
            md = FinoteTheme.spacing.md
            FinoteListRow(
                title = "Title",
                modifier = Modifier.testTag("row"),
                trailing = {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = "Remove",
                        onClick = {},
                        modifier = Modifier.testTag("button"),
                    )
                },
                isTrailingTouchTarget = true,
            )
        }

        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        val button = rule.onNodeWithTag("button", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(target.value, row.height.value, 0.01f)
        assertEquals(target.value, button.height.value, 0.01f)
        assertTrue("button $button must sit inside row $row", button.top >= row.top && button.bottom <= row.bottom)
        // The box overlaps the row's end padding, so the icon ends where a chevron or an amount does.
        val icon = rule.onNodeWithContentDescription("Remove", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals((row.right - md).value, icon.right.value, 0.01f)
        assertTrue("button $button must sit inside row $row", button.right <= row.right)
    }

    @Test
    fun `a single line row is the touch target tall`() {
        var target = 0.dp
        showInSection {
            target = FinoteTheme.sizes.touchTarget
            FinoteListRow(title = "Title", modifier = Modifier.testTag("row"))
        }

        val row = rule.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertEquals(target.value, row.height.value, 0.01f)
    }

    // A long click needs a click: a tap that does nothing would still ripple and be offered to TalkBack.
    @Test
    fun `a long click without a click gives the row no action`() {
        showInSection { FinoteListRow(title = "Title", modifier = Modifier.testTag("row"), onLongClick = {}) }

        rule
            .onNodeWithTag("row")
            .assertHasNoClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    // A hint with actions in a row (the account merge suggestion): a caption in the accent color, not a row title.
    @Test
    fun `an accent caption title is a caption in the primary color, a plain title is a row title`() {
        var caption: TextStyle? = null
        var rowTitle: TextStyle? = null
        var primary = Color.Unspecified
        rule.setContent {
            FinoteTheme {
                caption = FinoteTheme.typography.caption
                rowTitle = FinoteTheme.typography.rowTitle
                primary = FinoteTheme.scheme.primary
                Column {
                    FinoteListRow(title = "Hint", isAccentCaption = true)
                    FinoteListRow(title = "Plain")
                }
            }
        }

        val hint = rule.textLayout("Hint").layoutInput.style
        val plain = rule.textLayout("Plain").layoutInput.style
        assertEquals(checkNotNull(caption).fontSize, hint.fontSize)
        assertEquals(primary, hint.color)
        assertEquals(checkNotNull(rowTitle).fontSize, plain.fontSize)
        assertTrue("plain title must not be the accent", plain.color != primary)
    }
}
