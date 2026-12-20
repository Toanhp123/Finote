package io.github.toanhp123.finote.ui.cashentry.component

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.CashEntryState
import io.github.toanhp123.finote.ui.common.component.assertNoMidWordBreak
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class CashEntrySelectorsTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun string(id: Int) = context.getString(id)

    private val snacks =
        Category(
            id = "snacks",
            name = "Snacks",
            nameKey = null,
            icon = "",
            color = 0,
            type = CategoryType.EXPENSE,
            parentId = null,
            isSystemDefault = false,
            isHidden = false,
            sortOrder = 0,
            createdAt = 0,
            updatedAt = 0,
            deletedAt = null,
        )

    private fun showSelectors(
        note: String = "",
        fontScale: Float = 1f,
        categories: List<Category> = emptyList(),
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme {
                    Selectors(
                        state =
                            CashEntryState(
                                date = LocalDate.of(2026, 11, 15),
                                note = note,
                                categories = categories,
                                selectedCategoryIds = mapOf(TransactionType.EXPENSE to categories.firstOrNull()?.id),
                            ),
                        onIntent = {},
                        onDateClick = {},
                        modifier = Modifier.testTag("selectors"),
                    )
                }
            }
        }
    }

    private fun cell(label: Int) = rule.onNode(hasContentDescription(string(label), substring = true))

    @Test
    fun `each selector reads its label`() {
        showSelectors()

        listOf(R.string.cash_entry_account, R.string.cash_entry_category, R.string.cash_entry_date).forEach {
            rule
                .onNode(hasContentDescription("${string(it)}, ", substring = true))
                .assertHasClickAction()
        }
    }

    @Test
    fun `a blank note reads the label once`() {
        showSelectors()

        rule
            .onNodeWithContentDescription(string(R.string.cash_entry_note))
            .assertHasClickAction()
    }

    @Test
    fun `a filled note reads label then text`() {
        showSelectors(note = "lunch")

        rule
            .onNodeWithContentDescription("${string(R.string.cash_entry_note)}, lunch")
            .assertHasClickAction()
    }

    @Test
    fun `a selector is read once`() {
        showSelectors()

        rule.onAllNodesWithText(string(R.string.cash_entry_no_account)).assertCountEquals(0)
        rule.onAllNodesWithText(string(R.string.cash_entry_no_category)).assertCountEquals(0)
        rule.onAllNodesWithText(string(R.string.cash_entry_today)).assertCountEquals(0)
    }

    @Test
    fun `category name never breaks inside a word`() {
        showSelectors(fontScale = 2f, categories = listOf(snacks))

        // A selector reads as one node, so the text is only in the unmerged tree.
        rule.assertNoMidWordBreak("Snacks", useUnmergedTree = true)
    }

    @Test
    fun `date gets its own row at large font`() {
        showSelectors(fontScale = 2f)

        val row = rule.onNodeWithTag("selectors").getUnclippedBoundsInRoot()
        val date = cell(R.string.cash_entry_date).getUnclippedBoundsInRoot()
        val note = cell(R.string.cash_entry_note).getUnclippedBoundsInRoot()
        val tags = cell(R.string.tag_label).getUnclippedBoundsInRoot()
        assertEquals(row.width, date.width)
        assertTrue("note and tags sit below the date", note.top >= date.bottom && tags.top >= date.bottom)
        assertEquals(note.top, tags.top)
    }

    @Test
    fun `cells stay in one row at normal font`() {
        showSelectors(fontScale = 1f)

        val tops =
            listOf(R.string.cash_entry_date, R.string.cash_entry_note, R.string.tag_label)
                .map { cell(it).getUnclippedBoundsInRoot().top }
        assertEquals(1, tops.toSet().size)
    }
}
