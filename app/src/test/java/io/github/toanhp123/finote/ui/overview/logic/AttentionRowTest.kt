package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.ui.overview.attentionCategory
import io.github.toanhp123.finote.ui.overview.attentionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttentionRowTest {
    private val categories = List(4) { attentionCategory("c$it", "Name $it") }.associateBy { it.id }

    private fun ids(rows: List<AttentionRow>) =
        rows.map {
            when (it) {
                is AttentionRow.Budget -> it.category.id
                is AttentionRow.Uncategorized -> "uncategorized"
            }
        }

    @Test
    fun `at most 3 rows, categories first`() {
        val rows =
            attentionRows(List(4) { attentionStatus("c$it") }, uncategorizedCount = 9, categoriesById = categories)

        assertEquals(listOf("c0", "c1", "c2"), ids(rows))
    }

    @Test
    fun `the uncategorized row follows the categories while there is room`() {
        val rows =
            attentionRows(List(2) { attentionStatus("c$it") }, uncategorizedCount = 5, categoriesById = categories)

        assertEquals(listOf("c0", "c1", "uncategorized"), ids(rows))
        assertEquals(AttentionRow.Uncategorized(5), rows.last())
    }

    @Test
    fun `uncategorized alone is one row, none without a count`() {
        assertEquals(listOf("uncategorized"), ids(attentionRows(emptyList(), 2, categories)))
        assertTrue(attentionRows(emptyList(), 0, categories).isEmpty())
    }

    @Test
    fun `a budget whose category is missing or null is skipped`() {
        val noCategory = attentionStatus("c0").let { it.copy(budget = it.budget.copy(categoryId = null)) }
        val rows = attentionRows(listOf(attentionStatus("gone"), noCategory, attentionStatus("c1")), 0, categories)

        assertEquals(listOf("c1"), ids(rows))
        assertTrue(attentionRows(listOf(attentionStatus("gone")), 0, categories).isEmpty())
    }
}
