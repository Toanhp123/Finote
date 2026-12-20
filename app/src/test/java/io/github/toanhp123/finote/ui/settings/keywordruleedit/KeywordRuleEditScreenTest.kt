package io.github.toanhp123.finote.ui.settings.keywordruleedit

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.ui.common.component.display.SKELETON_TAG
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.keywordruleedit.logic.KeywordRuleDraft
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class KeywordRuleEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val save = ApplicationProvider.getApplicationContext<Context>().getString(R.string.cash_entry_save)
    private val categories = (0 until CATEGORY_COUNT).map { category("Category $it", it) }

    @Test
    fun `keyword rule form scrolls with the category list`() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                FinoteTheme {
                    KeywordRuleEditScreen(
                        state =
                            KeywordRuleEditState(
                                draft = KeywordRuleDraft("bun", "", "id0"),
                                categories = categories,
                            ),
                        onIntent = {},
                        onBack = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Save is pinned: it shows without scrolling and the whole form is one list that reaches the last category.
        rule.onNodeWithText(save).assertIsDisplayed()
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Category ${CATEGORY_COUNT - 1}"))
        rule.onNodeWithText("Category ${CATEGORY_COUNT - 1}").assertIsDisplayed()
        rule.onNodeWithText(save).assertIsDisplayed()
    }

    @Test
    fun `loading shows field skeleton blocks and no footer`() {
        rule.setContent {
            FinoteTheme {
                KeywordRuleEditScreen(
                    state = KeywordRuleEditState(),
                    onIntent = {},
                    onBack = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(FIELD_BLOCKS)
        rule.onNodeWithText(save).assertDoesNotExist()
    }

    @Test
    fun `a create form that is still loading already says new rule`() {
        rule.setContent {
            FinoteTheme {
                KeywordRuleEditScreen(
                    state = KeywordRuleEditState(isCreate = true),
                    onIntent = {},
                    onBack = {},
                )
            }
        }

        rule.onNodeWithText(title(R.string.keyword_rule_edit_title_new)).assertIsDisplayed()
    }

    private fun title(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun category(
        name: String,
        index: Int,
    ) = Category(
        id = "id$index",
        name = name,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = CategoryType.EXPENSE,
        parentId = null,
        isSystemDefault = false,
        isHidden = false,
        sortOrder = index,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )

    private companion object {
        const val CATEGORY_COUNT = 30
        const val FIELD_BLOCKS = 3
    }
}
