package io.github.toanhp123.finote.ui.settings.accountactions.logic

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LoadedAccountsTest {
    private val a = testAccount(id = "a")
    private val b = testAccount(id = "b")

    private fun state(
        openedId: String? = null,
        question: AccountQuestion? = null,
    ) = AccountActionsState(today = LocalDate.of(2026, 12, 24), openedId = openedId, question = question)

    private fun questionsAbout() =
        listOf(
            AccountQuestion.Reconcile("a"),
            AccountQuestion.MergeTarget("a", listOf(b)),
            AccountQuestion.Merge(MergeQuestion(a, b, count = 1)),
            AccountQuestion.Ignore("a", trashableCount = 1),
            AccountQuestion.Delete("a"),
        )

    @Test
    fun `the sheet of a gone account closes`() {
        val loaded = withAccounts(state(openedId = "a"), listOf(b))

        assertNull(loaded.state.openedId)
        assertEquals(listOf(b), loaded.state.accounts)
        assertEquals(setOf("a"), loaded.goneIds)
    }

    @Test
    fun `a question about a gone account closes`() {
        for (question in questionsAbout()) {
            val loaded = withAccounts(state(question = question), listOf(b))

            assertNull("$question", loaded.state.question)
            assertEquals("$question", setOf("a"), loaded.goneIds)
        }
    }

    @Test
    fun `a merge closes when its target is gone`() {
        val question = AccountQuestion.Merge(MergeQuestion(a, b, count = 1))

        val loaded = withAccounts(state(question = question), listOf(a))

        assertNull(loaded.state.question)
        assertEquals(setOf("b"), loaded.goneIds)
    }

    @Test
    fun `an account nothing is open about leaves the sheet and the question`() {
        for (question in questionsAbout()) {
            val loaded = withAccounts(state(openedId = "a", question = question), listOf(a, b))

            assertEquals("a", loaded.state.openedId)
            assertEquals(question, loaded.state.question)
            assertEquals(emptySet<String>(), loaded.goneIds)
        }
    }
}
