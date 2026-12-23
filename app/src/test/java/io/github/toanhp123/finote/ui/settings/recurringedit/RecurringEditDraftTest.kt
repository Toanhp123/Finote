package io.github.toanhp123.finote.ui.settings.recurringedit

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.accountOptions
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.categoryOptions
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.isNewSchedule
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.normalized
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.reminderChoices
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toPlanDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.withAccount
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.withType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurringEditDraftTest {
    private val start = LocalDate.of(2027, 1, 10)

    private val full = RecurringEditDraft(startDate = start, name = "Rent", amountText = "1000", accountId = "cash")

    @Test
    fun `save is off until name, amount and account are set`() {
        assertTrue(full.isSaveable)
        assertFalse(full.copy(name = "  ").isSaveable)
        assertFalse(full.copy(amountText = "").isSaveable)
        assertFalse(full.copy(amountText = "0").isSaveable)
        assertFalse(full.copy(accountId = null).isSaveable)
    }

    @Test
    fun `a transfer also needs a destination`() {
        val transfer = full.withType(TransactionType.TRANSFER)

        assertFalse(transfer.isSaveable)
        assertTrue(transfer.copy(toAccountId = "bank").isSaveable)
    }

    @Test
    fun `changing the type clears the category and the destination`() {
        val draft = full.copy(categoryId = "food", toAccountId = "bank")

        val income = draft.withType(TransactionType.INCOME)

        assertNull(income.categoryId)
        assertNull(income.toAccountId)
        assertEquals(draft, draft.withType(TransactionType.EXPENSE))
    }

    @Test
    fun `picking the destination as the source clears the destination`() {
        val draft = full.copy(toAccountId = "bank")

        assertNull(draft.withAccount("bank").toAccountId)
        assertEquals("bank", draft.withAccount("other").toAccountId)
    }

    @Test
    fun `automatic writing with 0 days moves the reminder to 1`() {
        val draft = full.copy(shouldAutoCreate = true, remindDaysBefore = 0)

        assertEquals(1, draft.normalized(isTracked = false).remindDaysBefore)
        // On a tracked account the app never writes, so the day itself stays a choice.
        assertEquals(0, draft.normalized(isTracked = true).remindDaysBefore)
        assertEquals(0, draft.copy(shouldAutoCreate = false).normalized(isTracked = false).remindDaysBefore)
    }

    @Test
    fun `an automatic plan does not offer the day itself`() {
        assertEquals(listOf(1, 3, 7), reminderChoices(isAutomatic = true))
        assertEquals(listOf(0, 1, 3, 7), reminderChoices(isAutomatic = false))
    }

    @Test
    fun `a new schedule is a new plan or a changed repeat or first date`() {
        val stored = testPlan()
        val draft = stored.toEditDraft()

        assertTrue(draft.isNewSchedule(null))
        assertFalse(draft.copy(name = "Other", amountText = "5", remindDaysBefore = 3).isNewSchedule(stored))
        assertTrue(draft.copy(frequency = RecurrenceFrequency.WEEKLY).isNewSchedule(stored))
        assertTrue(draft.copy(intervalText = "2").isNewSchedule(stored))
        assertTrue(draft.copy(startDate = start).isNewSchedule(stored))
    }

    @Test
    fun `a stored plan saves back unchanged`() {
        val stored =
            testPlan(merchantName = "Shop", categoryId = "food", interval = 2, shouldAutoCreate = true)

        val saved = stored.toEditDraft().toPlanDraft(stored.id)

        assertEquals(stored.id, saved.id)
        assertEquals(stored.name, saved.name)
        assertEquals(stored.amount, saved.amount)
        assertEquals(stored.categoryId, saved.categoryId)
        assertEquals("Shop", saved.merchantName)
        assertEquals(2, saved.intervalCount)
        assertEquals(stored.startDate, saved.startDate)
        assertTrue(saved.shouldAutoCreate)
    }

    @Test
    fun `no name, amount or merchant in the text of a draft`() {
        val text = full.copy(name = "Secretname", amountText = "987654", merchantName = "Secretshop").toString()

        assertFalse(text.contains("Secret"))
        assertFalse(text.contains("987654"))
    }

    @Test
    fun `each refusal names its field or the form`() {
        fun of(
            error: RecurringError,
            draft: RecurringEditDraft = full,
        ) = error.toEditError(draft)

        assertEquals(RecurringEditError.NAME, of(RecurringError.InvalidName))
        assertEquals(RecurringEditError.AMOUNT, of(RecurringError.InvalidAmount))
        assertEquals(
            RecurringEditError.INTERVAL,
            of(RecurringError.InvalidSchedule, full.copy(intervalText = "0")),
        )
        assertEquals(
            RecurringEditError.INTERVAL,
            of(RecurringError.InvalidSchedule, full.copy(intervalText = "100")),
        )
        assertEquals(RecurringEditError.START_DATE, of(RecurringError.InvalidSchedule))
        assertEquals(RecurringEditError.ACCOUNT, of(RecurringError.AccountUnusable))
        assertEquals(RecurringEditError.TRANSFER, of(RecurringError.InvalidTransfer))
        assertEquals(RecurringEditError.CATEGORY, of(RecurringError.InvalidCategory))
        assertEquals(RecurringEditError.FAILED, of(RecurringError.NotFound))
        assertEquals(RecurringEditError.FAILED, of(RecurringError.PeriodChanged))
    }

    @Test
    fun `only usable accounts can be picked`() {
        val accounts =
            listOf(
                testAccount(id = "a"),
                testAccount(id = "b").copy(isArchived = true),
                testAccount(id = "c").copy(isIgnored = true),
            )

        assertEquals(listOf("a"), accountOptions(accounts).map { it.id })
    }

    @Test
    fun `categories are of the type, children after their parent, hidden ones only when picked`() {
        val categories =
            listOf(
                category("food"),
                category("ride"),
                category("salary", type = CategoryType.INCOME),
                category("coffee", parentId = "food"),
                category("old", isHidden = true),
            )

        val expense = categoryOptions(categories, TransactionType.EXPENSE, selectedId = null)
        assertEquals(listOf("food", "coffee", "ride"), expense.map { it.id })
        assertEquals(listOf(false, true, false), expense.map { it.isChild })
        val income = categoryOptions(categories, TransactionType.INCOME, selectedId = null)
        assertEquals(listOf("salary"), income.map { it.id })
        val withHidden = categoryOptions(categories, TransactionType.EXPENSE, selectedId = "old")
        assertEquals(listOf("food", "coffee", "ride", "old"), withHidden.map { it.id })
    }

    private fun category(
        id: String,
        type: CategoryType = CategoryType.EXPENSE,
        parentId: String? = null,
        isHidden: Boolean = false,
    ) = Category(
        id = id,
        name = id,
        nameKey = null,
        icon = "restaurant",
        color = 0,
        type = type,
        parentId = parentId,
        isSystemDefault = false,
        isHidden = isHidden,
        sortOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
    )
}
