package io.github.toanhp123.finote.ui.budgetedit

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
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
class BudgetEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    // The override wraps the host: the sheet reads the density of the host.
    private fun show(
        state: BudgetEditState,
        fontScale: Float = 1f,
        onIntent: (BudgetEditIntent) -> Unit = {},
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme { FinoteModalHost { BudgetEditScreen(state = state, onIntent = onIntent) } }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `footer has no save button while loading`() {
        show(BudgetEditState(id = "b1"))

        // The title is the sheet's; the fields show as blocks; Save would write defaults over the stored values.
        rule.onNodeWithText(text(R.string.budget_edit_title)).assertIsDisplayed()
        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(SKELETON_BLOCKS)
        rule.onNodeWithText(text(R.string.budget_edit_save)).assertDoesNotExist()
    }

    @Test
    fun `form error line sits above save in the footer at font scale 2`() {
        show(
            BudgetEditState(id = "b1", isLoading = false, formError = BudgetEditError.FAILED, limitText = "1000"),
            fontScale = 2f,
        )

        val error = rule.onNodeWithText(text(R.string.budget_error_failed))
        val save = rule.onNodeWithText(text(R.string.budget_edit_save))
        error.assertIsDisplayed()
        save.assertIsDisplayed()
        val errorBottom = error.getBoundsInRoot().bottom
        val saveTop = save.getBoundsInRoot().top
        assertTrue("error=$errorBottom save=$saveTop", errorBottom <= saveTop)
    }

    // The threshold chips end the content in create mode, above the pinned Save. The sheet scrolls its content, which
    // clips at the last chip unless it pads `xs` below, so the 4dp of the chip's 48dp touch target would be lost.
    @Test
    fun `a tap 3dp below a threshold chip, above the footer, picks that chip`() {
        val intents = mutableListOf<BudgetEditIntent>()
        show(BudgetEditState(isLoading = false, limitText = "1000"), onIntent = { intents += it })

        rule.onNodeWithText(text(R.string.overview_share, 50)).performTouchInput {
            click(Offset(centerX, height + 3.dp.toPx()))
        }

        assertEquals(listOf<BudgetEditIntent>(BudgetEditIntent.ThresholdPicked(50)), intents)
    }

    private companion object {
        const val SKELETON_BLOCKS = 3
    }
}
