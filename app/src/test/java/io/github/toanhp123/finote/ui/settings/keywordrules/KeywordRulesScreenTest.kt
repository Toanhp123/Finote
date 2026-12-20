package io.github.toanhp123.finote.ui.settings.keywordrules

import android.content.Context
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
class KeywordRulesScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `loading does not say there are no rules`() {
        rule.setContent {
            FinoteTheme { KeywordRulesScreen(state = KeywordRulesState(isLoading = true), onIntent = {}, onBack = {}) }
        }

        rule.onNodeWithText(context.getString(R.string.keyword_rules_empty_title)).assertDoesNotExist()
    }
}
