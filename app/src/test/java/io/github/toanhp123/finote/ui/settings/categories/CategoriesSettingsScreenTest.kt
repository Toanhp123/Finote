package io.github.toanhp123.finote.ui.settings.categories

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class CategoriesSettingsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(id: Int) = context.getString(id)

    private fun show(state: CategoriesSettingsState) {
        rule.setContent {
            FinoteTheme { CategoriesSettingsScreen(state = state, onIntent = {}, onBack = {}) }
        }
    }

    @Test
    fun `loading keeps the tabs and does not say the list is empty`() {
        show(CategoriesSettingsState(isLoading = true))

        rule.onNodeWithText(text(R.string.categories_tab_expense)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.categories_empty_title)).assertDoesNotExist()
    }

    @Test
    fun `a load error keeps the tabs and shows the error state`() {
        show(CategoriesSettingsState(isLoading = false, hasError = true))

        rule.onNodeWithText(text(R.string.categories_tab_expense)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.categories_empty_title)).assertDoesNotExist()
    }
}
