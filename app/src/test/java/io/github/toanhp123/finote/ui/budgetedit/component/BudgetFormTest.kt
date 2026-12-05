package io.github.toanhp123.finote.ui.budgetedit.component

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.budgetedit.BudgetEditState
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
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
class BudgetFormTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `the rollover switch row has its title at the sheet content edge`() {
        val title = ApplicationProvider.getApplicationContext<Context>().getString(R.string.budget_edit_rollover)
        var contentStart: Dp = 0.dp
        rule.setContent {
            // Inline mode draws the sheet in one window, so the root left is the sheet left.
            CompositionLocalProvider(LocalInspectionMode provides true) {
                FinoteTheme(dynamicColor = false) {
                    contentStart = FinoteTheme.spacing.lg
                    FinoteBottomSheet(isVisible = true, onDismiss = {}) {
                        BudgetForm(state = BudgetEditState(isLoading = false), onIntent = {})
                    }
                }
            }
        }

        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val text = rule.onNodeWithText(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals((root.left + contentStart).value, text.left.value, 0.01f)
    }
}
