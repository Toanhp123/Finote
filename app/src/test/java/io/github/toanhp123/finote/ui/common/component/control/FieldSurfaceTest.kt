package io.github.toanhp123.finote.ui.common.component.control

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class FieldSurfaceTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var idle = Color.Unspecified
    private var focused = Color.Unspecified
    private var error = Color.Unspecified
    private var hairline = Color.Unspecified
    private var outline = Color.Unspecified
    private var primary = Color.Unspecified
    private var expense = Color.Unspecified

    private fun compose() {
        rule.setContent {
            FinoteTheme {
                idle = fieldBorderColor(FieldState.Idle)
                focused = fieldBorderColor(FieldState.Focused)
                error = fieldBorderColor(FieldState.Error)
                hairline = FinoteTheme.colors.hairline
                outline = FinoteTheme.scheme.outline
                primary = FinoteTheme.scheme.primary
                expense = FinoteTheme.colors.expense.color
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `idle field draws a hairline, not the outline`() {
        compose()
        assertEquals(hairline, idle)
        assertNotEquals(outline, idle)
    }

    @Test
    fun `focus draws the accent`() {
        compose()
        assertEquals(primary, focused)
    }

    @Test
    fun `error wins and draws red`() {
        compose()
        assertEquals(expense, error)
    }
}
