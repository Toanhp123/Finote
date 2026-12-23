package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.error.MergeRejection
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountRulesTest {
    private fun bank(
        id: String,
        pkg: String? = "vcb",
        deletedAt: Long? = null,
        type: AccountType = AccountType.BANK,
    ) = testAccount(id = id).copy(bankPackageName = pkg, deletedAt = deletedAt, type = type)

    // checkNew

    @Test
    fun `new valid account is allowed, negative initial balance too`() {
        assertNull(AccountRules.checkNew(testAccount()))
        assertNull(AccountRules.checkNew(testAccount(initialBalance = -300_000L)))
    }

    @Test
    fun `new blank name is BlankName`() {
        assertEquals(AccountError.BlankName, AccountRules.checkNew(testAccount(name = "")))
        assertEquals(AccountError.BlankName, AccountRules.checkNew(testAccount(name = "   ")))
    }

    @Test
    fun `new non VND currency is UnsupportedCurrency`() =
        assertEquals(AccountError.UnsupportedCurrency, AccountRules.checkNew(testAccount(currency = "USD")))

    @Test
    fun `new blank name wins over a bad currency`() =
        assertEquals(AccountError.BlankName, AccountRules.checkNew(testAccount(name = " ", currency = "USD")))

    // checkUpdate

    @Test
    fun `update with a blank name is BlankName, a normal name is allowed`() {
        assertEquals(AccountError.BlankName, AccountRules.checkUpdate(testAccount(name = "  ")))
        assertNull(AccountRules.checkUpdate(testAccount()))
    }

    // card fields

    private fun card(
        limit: Long? = null,
        statementDay: Int? = null,
        dueDay: Int? = null,
    ) = testAccount(type = AccountType.CREDIT_CARD).copy(
        bankPackageName = "vcb",
        creditLimit = limit,
        statementDay = statementDay,
        dueDay = dueDay,
    )

    private fun assertCardError(
        expected: AccountError?,
        account: Account,
    ) {
        assertEquals(expected, AccountRules.checkNew(account))
        assertEquals(expected, AccountRules.checkUpdate(account))
        assertEquals(expected, AccountRules.checkCardUpdate(card(), account))
    }

    @Test
    fun `card fields on a bank account is CardFieldOnNonCard`() {
        assertCardError(AccountError.CardFieldOnNonCard, testAccount().copy(creditLimit = 1_000_000L))
        assertCardError(AccountError.CardFieldOnNonCard, testAccount().copy(statementDay = 5))
        assertCardError(AccountError.CardFieldOnNonCard, testAccount().copy(dueDay = 20))
    }

    @Test
    fun `credit limit 0 is InvalidCreditLimit`() {
        assertCardError(AccountError.InvalidCreditLimit, card(limit = 0L))
        assertCardError(AccountError.InvalidCreditLimit, card(limit = -1L))
    }

    @Test
    fun `statement day 32 is InvalidCardDay`() = assertCardError(AccountError.InvalidCardDay, card(statementDay = 32))

    @Test
    fun `due day 0 is InvalidCardDay`() = assertCardError(AccountError.InvalidCardDay, card(dueDay = 0))

    @Test
    fun `card with limit and days 1 and 31 is allowed`() {
        assertCardError(null, card(limit = 1L, statementDay = 1, dueDay = 31))
        assertCardError(null, card(limit = 10_000_000L, statementDay = 31, dueDay = 1))
    }

    @Test
    fun `new card without bank app is NoBankApp`() =
        assertEquals(AccountError.NoBankApp, AccountRules.checkNew(testAccount(type = AccountType.CREDIT_CARD)))

    @Test
    fun `clearing a set limit is CreditLimitCleared`() {
        assertEquals(
            AccountError.CreditLimitCleared,
            AccountRules.checkCardUpdate(card(limit = 5_000_000L), card()),
        )
        assertNull(AccountRules.checkCardUpdate(card(limit = 5_000_000L), card(limit = 6_000_000L)))
    }

    // checkDelete

    @Test
    fun `delete with no live transactions is allowed`() = assertNull(AccountRules.checkDelete(0, 0))

    @Test
    fun `delete with live transactions is HasTransactions`() =
        assertEquals(AccountError.HasTransactions, AccountRules.checkDelete(1, 1))

    @Test
    fun `delete with a recurring plan is HasRecurringPlans`() =
        assertEquals(AccountError.HasRecurringPlans, AccountRules.checkDelete(0, 1))

    // checkMerge

    private fun checkMerge(
        sourceId: String = "a",
        targetId: String = "b",
        source: Account? = bank("a"),
        target: Account? = bank("b"),
        transfersBetween: Int = 0,
        plansBetween: Int = 0,
    ) = AccountRules.checkMerge(sourceId, targetId, source, target, transfersBetween, plansBetween)

    @Test
    fun `merge of two live accounts of one bank without transfers is allowed`() = assertNull(checkMerge())

    @Test
    fun `merge into itself is SAME_ACCOUNT`() =
        assertEquals(MergeRejection.SAME_ACCOUNT, checkMerge(sourceId = "a", targetId = "a", target = bank("a")))

    @Test
    fun `merge with a missing or deleted account is ACCOUNT_GONE`() {
        assertEquals(MergeRejection.ACCOUNT_GONE, checkMerge(source = bank("a", deletedAt = 5L)))
        assertEquals(MergeRejection.ACCOUNT_GONE, checkMerge(target = bank("b", deletedAt = 5L)))
        assertEquals(MergeRejection.ACCOUNT_GONE, checkMerge(target = null))
        assertEquals(MergeRejection.ACCOUNT_GONE, checkMerge(source = null))
    }

    @Test
    fun `merge across banks or without a bank key is DIFFERENT_BANK`() {
        assertEquals(MergeRejection.DIFFERENT_BANK, checkMerge(target = bank("b", pkg = "other")))
        assertEquals(MergeRejection.DIFFERENT_BANK, checkMerge(target = bank("b", pkg = null)))
        assertEquals(MergeRejection.DIFFERENT_BANK, checkMerge(source = bank("a", pkg = null)))
        assertEquals(
            MergeRejection.DIFFERENT_BANK,
            checkMerge(source = bank("a", pkg = null), target = bank("b", pkg = null)),
        )
    }

    @Test
    fun `merge of different types is DIFFERENT_TYPE`() {
        assertEquals(
            MergeRejection.DIFFERENT_TYPE,
            checkMerge(target = bank("b", type = AccountType.CREDIT_CARD)),
        )
        assertEquals(
            MergeRejection.DIFFERENT_TYPE,
            checkMerge(source = bank("a", type = AccountType.WALLET)),
        )
    }

    @Test
    fun `merge with a transfer between the two is HAS_TRANSFER`() =
        assertEquals(MergeRejection.HAS_TRANSFER, checkMerge(transfersBetween = 1))

    @Test
    fun `merge with a transfer plan between the two is HAS_RECURRING_PLAN`() =
        assertEquals(MergeRejection.HAS_RECURRING_PLAN, checkMerge(plansBetween = 1))

    @Test
    fun `merge rejection order is same, gone, bank, type, transfer, plan`() {
        val gone = bank("a", pkg = "x", deletedAt = 5L)

        assertEquals(MergeRejection.SAME_ACCOUNT, checkMerge("a", "a", gone, null, 1))
        assertEquals(
            MergeRejection.ACCOUNT_GONE,
            checkMerge(source = gone, target = bank("b", pkg = "y"), transfersBetween = 1),
        )
        assertEquals(
            MergeRejection.DIFFERENT_BANK,
            checkMerge(target = bank("b", pkg = "y", type = AccountType.CREDIT_CARD), transfersBetween = 1),
        )
        assertEquals(
            MergeRejection.DIFFERENT_TYPE,
            checkMerge(target = bank("b", type = AccountType.CREDIT_CARD), transfersBetween = 1),
        )
        assertEquals(MergeRejection.HAS_TRANSFER, checkMerge(transfersBetween = 1, plansBetween = 1))
    }
}
