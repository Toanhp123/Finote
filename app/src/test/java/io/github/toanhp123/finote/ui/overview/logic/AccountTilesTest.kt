package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class AccountTilesTest {
    private val today = LocalDate.of(2026, 11, 15)
    private val names = mapOf("vcb" to "Vietcombank")

    // why: one named default per account field the tile tests vary.
    @Suppress("LongParameterList")
    private fun account(
        id: String,
        pkg: String? = "vcb",
        sortOrder: Int = 0,
        balance: Long = 0L,
        type: AccountType = AccountType.BANK,
        dueDay: Int? = null,
    ): Account =
        testAccount(id = id, name = id, initialBalance = balance, type = type)
            .copy(bankPackageName = pkg, sortOrder = sortOrder, dueDay = dueDay)

    private fun card(
        id: String,
        pkg: String? = "vcb",
        sortOrder: Int = 0,
        dueDay: Int? = 5,
    ) = account(id, pkg, sortOrder, balance = -50L, type = AccountType.CREDIT_CARD, dueDay = dueDay)

    private fun tiles(vararg accounts: Account) = accountTiles(accounts.toList(), names, today)

    @Test
    fun `accounts of one bank share a tile and its card has its own, with the next due date`() {
        val card = card("card", sortOrder = 2)

        val result = tiles(account("a", balance = 100L), account("b", balance = 20L, sortOrder = 1), card)

        assertEquals(
            listOf(
                AccountTile.Bank("vcb", "Vietcombank", count = 2, total = 120L),
                AccountTile.Single(card, LocalDate.of(2026, 12, 5)),
            ),
            result,
        )
    }

    @Test
    fun `one account and one card of a bank are two singles`() {
        val account = account("a")
        val card = card("card", sortOrder = 1)

        assertEquals(
            listOf(AccountTile.Single(account, null), AccountTile.Single(card, LocalDate.of(2026, 12, 5))),
            tiles(account, card),
        )
    }

    @Test
    fun `ignored, archived and deleted accounts have no tile and are not counted`() {
        val result =
            tiles(
                account("a", balance = 100L),
                account("b", balance = 20L, sortOrder = 1),
                account("ignored", balance = 7L).copy(isIgnored = true),
                account("archived", balance = 7L).copy(isArchived = true),
                account("deleted", balance = 7L).copy(deletedAt = 1L),
                card("oldCard").copy(isArchived = true),
                card("mutedCard").copy(isIgnored = true),
            )

        assertEquals(listOf(AccountTile.Bank("vcb", "Vietcombank", count = 2, total = 120L)), result)
    }

    @Test
    fun `a bank with one usable and one ignored account is a single tile`() {
        val account = account("a")

        assertEquals(
            listOf(AccountTile.Single(account, null)),
            tiles(account, account("b").copy(isIgnored = true)),
        )
    }

    @Test
    fun `tiles follow sortOrder, a card among the other accounts`() {
        val cash = account("cash", pkg = null, sortOrder = 3)
        val card = card("card", sortOrder = 1, dueDay = null)

        val result =
            tiles(cash, account("v2", sortOrder = 4), card, account("v1", sortOrder = 0), account("mb", "mb", 2))

        assertEquals(
            listOf("vcb", "card", "mb", "cash"),
            result.map {
                when (it) {
                    is AccountTile.Single -> it.account.id
                    is AccountTile.Bank -> it.packageName
                }
            },
        )
    }

    @Test
    fun `a bank whose name is not read shows its package`() {
        val result = accountTiles(listOf(account("a", "x.y"), account("b", "x.y")), emptyMap(), today)

        assertEquals("x.y", (result.single() as AccountTile.Bank).bankName)
    }

    @Test
    fun `a bank total past the Long range fails instead of wrapping`() {
        assertThrows(ArithmeticException::class.java) {
            tiles(account("a", balance = Long.MAX_VALUE), account("b", balance = 1L, sortOrder = 1))
        }
    }

    @Test
    fun `a tile never prints a name or an amount`() {
        val single = AccountTile.Single(account("id1", balance = 987_654L).copy(name = "Payroll"), null)
        val bank = AccountTile.Bank("vcb", "Vietcombank", count = 2, total = 987_654L)

        assertFalse("$single".contains("Payroll") || "$single".contains("987"))
        assertFalse("$bank".contains("987"))
    }
}
