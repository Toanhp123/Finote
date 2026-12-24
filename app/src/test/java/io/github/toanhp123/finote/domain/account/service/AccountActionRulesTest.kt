package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.AccountAction.ARCHIVE
import io.github.toanhp123.finote.domain.account.model.AccountAction.DELETE
import io.github.toanhp123.finote.domain.account.model.AccountAction.EDIT
import io.github.toanhp123.finote.domain.account.model.AccountAction.FOLLOW_AGAIN
import io.github.toanhp123.finote.domain.account.model.AccountAction.IGNORE
import io.github.toanhp123.finote.domain.account.model.AccountAction.MERGE
import io.github.toanhp123.finote.domain.account.model.AccountAction.RECONCILE
import io.github.toanhp123.finote.domain.account.model.AccountAction.SET_PRIMARY
import io.github.toanhp123.finote.domain.account.model.AccountAction.UNARCHIVE
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.SYSTEM_CASH_ACCOUNT_ID
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountActionRulesTest {
    private fun account(
        id: String = "a",
        type: AccountType = AccountType.BANK,
        bank: String? = "vcb",
    ) = Account(
        id = id,
        name = id,
        type = type,
        initialBalance = 0L,
        currentBalance = 0L,
        currency = "VND",
        icon = "bank",
        color = 0,
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = true,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
        bankPackageName = bank,
    )

    private val source = account()
    private val other = account(id = "b")
    private val all = listOf(EDIT, RECONCILE, SET_PRIMARY, MERGE, IGNORE, ARCHIVE, DELETE)

    private fun assertActions(
        expected: List<AccountAction>,
        account: Account,
        second: Account? = other,
    ) = assertEquals(expected, AccountActionRules.actionsOf(account, listOfNotNull(account, second)))

    @Test
    fun `a usable bank account with a merge candidate has every action`() = assertActions(all, source)

    @Test
    fun `no merge without a candidate of the same bank and type`() {
        assertActions(all - MERGE, source, second = null)
        assertActions(all - MERGE, source, other.copy(isArchived = true))
        assertActions(all - MERGE, source, other.copy(type = AccountType.CREDIT_CARD))
    }

    @Test
    fun `the primary account has no set primary`() = assertActions(all - SET_PRIMARY, source.copy(isPrimary = true))

    @Test
    fun `a provisional start has no reconcile`() = assertActions(all - RECONCILE, source.copy(isInitialized = false))

    @Test
    fun `an ignored account can be followed again`() =
        assertActions(listOf(EDIT, MERGE, FOLLOW_AGAIN, ARCHIVE, DELETE), source.copy(isIgnored = true))

    @Test
    fun `an archived account can be unarchived`() =
        assertActions(listOf(EDIT, MERGE, IGNORE, UNARCHIVE, DELETE), source.copy(isArchived = true))

    @Test
    fun `an archived and ignored account lists both ways back`() =
        assertActions(
            listOf(EDIT, MERGE, FOLLOW_AGAIN, UNARCHIVE, DELETE),
            source.copy(isArchived = true, isIgnored = true),
        )

    @Test
    fun `a wallet without a bank app has no bank actions`() =
        assertActions(
            listOf(EDIT, RECONCILE, SET_PRIMARY, ARCHIVE, DELETE),
            account(type = AccountType.WALLET, bank = null),
        )

    @Test
    fun `accounts without a bank app never merge`() {
        val first = account(bank = null)
        val second = account(id = "b", bank = null)

        assertActions(all - MERGE - IGNORE, first, second)
        assertActions(all - MERGE - IGNORE, second, first)
    }

    @Test
    fun `the provisional seeded cash account can only be edited, starred and archived`() =
        assertActions(
            listOf(EDIT, SET_PRIMARY, ARCHIVE),
            account(id = SYSTEM_CASH_ACCOUNT_ID, type = AccountType.CASH, bank = null).copy(isInitialized = false),
        )
}
