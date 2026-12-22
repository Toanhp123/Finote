package io.github.toanhp123.finote.domain.account.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CreditCardTest {
    private val today = LocalDate.of(2026, 11, 15)

    private fun card(
        balance: Long,
        creditLimit: Long? = 10_000_000L,
        statementDay: Int? = null,
        dueDay: Int? = null,
    ) = Account(
        id = "card",
        name = "card",
        type = AccountType.CREDIT_CARD,
        initialBalance = 0L,
        currentBalance = balance,
        currency = "VND",
        icon = "card",
        color = 0,
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = true,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
        creditLimit = creditLimit,
        statementDay = statementDay,
        dueDay = dueDay,
    )

    @Test
    fun `card reading is available minus limit`() {
        assertEquals(-1_200_000L, cardReading(creditLimit = 10_000_000L, availableCredit = 8_800_000L))
        assertEquals(0L, cardReading(creditLimit = 10_000_000L, availableCredit = 10_000_000L))
        assertEquals(500_000L, cardReading(creditLimit = 10_000_000L, availableCredit = 10_500_000L))
    }

    @Test
    fun `card reading is null without a limit`() {
        assertNull(cardReading(creditLimit = null, availableCredit = 8_800_000L))
        assertNull(cardReading(creditLimit = 10_000_000L, availableCredit = null))
    }

    @Test
    fun `card reading is null for available 0`() {
        assertNull(cardReading(creditLimit = 10_000_000L, availableCredit = 0L))
    }

    @Test
    fun `debt of a negative balance`() {
        val summary = cardSummary(card(balance = -1_200_000L, statementDay = 20, dueDay = 5), today)

        assertEquals(
            CardSummary(
                debt = 1_200_000L,
                available = 8_800_000L,
                usedPercent = 12,
                nextStatement = LocalDate.of(2026, 11, 20),
                nextDue = LocalDate.of(2026, 12, 5),
            ),
            summary,
        )
    }

    @Test
    fun `positive balance has debt 0`() {
        val summary = cardSummary(card(balance = 500_000L), today)

        assertEquals(0L, summary.debt)
        assertEquals(10_000_000L, summary.available)
        assertEquals(0, summary.usedPercent)
    }

    @Test
    fun `over the limit gives available below 0 and used above 100`() {
        val summary = cardSummary(card(balance = -12_000_000L), today)

        assertEquals(-2_000_000L, summary.available)
        assertEquals(120, summary.usedPercent)
    }

    @Test
    fun `used percent rounds half up`() {
        assertEquals(13, cardSummary(card(balance = -125L, creditLimit = 1_000L), today).usedPercent)
        assertEquals(12, cardSummary(card(balance = -124L, creditLimit = 1_000L), today).usedPercent)
        // An odd limit: 1 of 3 is 33.3, 2 of 3 is 66.7.
        assertEquals(33, cardSummary(card(balance = -1L, creditLimit = 3L), today).usedPercent)
        assertEquals(67, cardSummary(card(balance = -2L, creditLimit = 3L), today).usedPercent)
    }

    @Test
    fun `used percent overflow is null`() {
        // debt × 100 overflows Long.
        assertNull(cardSummary(card(balance = -Long.MAX_VALUE), today).usedPercent)
        // The percent itself does not fit an Int.
        assertNull(cardSummary(card(balance = -1_000_000_000L, creditLimit = 1L), today).usedPercent)
    }

    @Test
    fun `no limit gives null available and used`() {
        val summary = cardSummary(card(balance = -1_200_000L, creditLimit = null), today)

        assertEquals(CardSummary(1_200_000L, null, null, null, null), summary)
    }

    @Test
    fun `summary toString prints no money`() {
        val summary = cardSummary(card(balance = -1_200_000L), today)

        assertEquals("CardSummary(nextStatement=null, nextDue=null)", summary.toString())
    }

    @Test
    fun `day 31 in February is the last day`() {
        assertEquals(LocalDate.of(2026, 2, 28), nextDayOfMonth(31, LocalDate.of(2026, 2, 1)))
        assertEquals(LocalDate.of(2028, 2, 29), nextDayOfMonth(31, LocalDate.of(2028, 2, 29)))
        // Past the day: the next month is the one that clamps.
        assertEquals(LocalDate.of(2026, 2, 28), nextDayOfMonth(30, LocalDate.of(2026, 1, 31)))
    }

    @Test
    fun `today equal to the day is today`() {
        assertEquals(today, nextDayOfMonth(15, today))
    }

    @Test
    fun `December to January`() {
        assertEquals(LocalDate.of(2027, 1, 5), nextDayOfMonth(5, LocalDate.of(2026, 12, 20)))
    }
}
