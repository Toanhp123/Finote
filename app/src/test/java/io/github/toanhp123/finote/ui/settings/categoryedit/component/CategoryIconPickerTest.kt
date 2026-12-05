package io.github.toanhp123.finote.ui.settings.categoryedit.component

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.format.CategoryIconGroups
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class CategoryIconPickerTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `icon descriptions are unique across groups`() {
        rule.setContent { FinoteTheme(dynamicColor = false) { CategoryIconPicker(selected = "", onPick = {}) } }

        val descriptions =
            rule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
                .fetchSemanticsNodes()
                .map { it.config[SemanticsProperties.ContentDescription].single() }

        assertEquals(CategoryIconGroups.values.sumOf { it.size }, descriptions.size)
        assertEquals(descriptions.size, descriptions.distinct().size)
    }
}
