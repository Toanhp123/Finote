package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class RefundRulesTest {
    private fun spend(
        amount: Long = 200L,
        id: String = "spend",
        deleted: Boolean = false,
        type: TransactionType = TransactionType.EXPENSE,
        merchant: String? = null,
    ) = tx(type, amount).copy(id = id, deletedAt = if (deleted) 1L else null, merchantName = merchant)

    private fun refund(
        amount: Long,
        id: String,
        deleted: Boolean = false,
        link: String? = "spend",
    ) = tx(
        TransactionType.REFUND,
        amount,
    ).copy(id = id, deletedAt = if (deleted) 1L else null, refundForTransactionId = link)

    @Test
    fun `room left with no refunds is the amount`() =
        assertEquals(200L, RefundRules.roomLeft(spend(), emptyList(), null))

    @Test
    fun `room left ignores deleted refunds`() =
        assertEquals(
            150L,
            RefundRules.roomLeft(spend(), listOf(refund(50, "a"), refund(100, "b", deleted = true)), null),
        )

    @Test
    fun `room left excludes the edited row`() =
        assertEquals(150L, RefundRules.roomLeft(spend(), listOf(refund(100, "a"), refund(50, "b")), "a"))

    @Test
    fun `room left overflow throws ArithmeticException`() {
        val refunds = listOf(refund(Long.MAX_VALUE, "a"), refund(1, "b"))
        assertThrows(ArithmeticException::class.java) { RefundRules.roomLeft(spend(), refunds, null) }
    }

    @Test
    fun `check link at the limit passes`() =
        assertNull(RefundRules.checkLink(150, spend(), listOf(refund(50, "a")), null))

    @Test
    fun `check link one over is RefundExceedsOriginal with the room`() =
        assertEquals(
            TransactionError.RefundExceedsOriginal(150),
            RefundRules.checkLink(151, spend(), listOf(refund(50, "a")), null),
        )

    @Test
    fun `check link to an income is InvalidRefundLink`() =
        assertEquals(
            TransactionError.InvalidRefundLink,
            RefundRules.checkLink(1, spend(type = TransactionType.INCOME), emptyList(), null),
        )

    @Test
    fun `check link to a deleted spend is InvalidRefundLink`() =
        assertEquals(
            TransactionError.InvalidRefundLink,
            RefundRules.checkLink(1, spend(deleted = true), emptyList(), null),
        )

    @Test
    fun `check link to null is InvalidRefundLink`() =
        assertEquals(TransactionError.InvalidRefundLink, RefundRules.checkLink(1, null, emptyList(), null))

    @Test
    fun `original of a live spend is the target`() {
        val target = spend()
        assertSame(target, RefundRules.originalOf(refund(10, "r"), target))
    }

    @Test
    fun `original of a deleted target is null`() =
        assertNull(RefundRules.originalOf(refund(10, "r"), spend(deleted = true)))

    @Test
    fun `original of a missing target is null`() = assertNull(RefundRules.originalOf(refund(10, "r"), null))

    @Test
    fun `original of another row or an income is null`() {
        assertNull(RefundRules.originalOf(refund(10, "r"), spend(id = "other")))
        assertNull(RefundRules.originalOf(refund(10, "r"), spend(type = TransactionType.INCOME)))
    }

    @Test
    fun `spend edit below refunds is RefundsExceedAmount`() =
        assertEquals(
            TransactionError.RefundsExceedAmount,
            RefundRules.checkSpendEdit(149, TransactionType.EXPENSE, listOf(refund(100, "a"), refund(50, "b"))),
        )

    @Test
    fun `spend edit to the refund sum passes`() =
        assertNull(RefundRules.checkSpendEdit(150, TransactionType.EXPENSE, listOf(refund(100, "a"), refund(50, "b"))))

    @Test
    fun `spend edit to income with refunds is SpendHasRefunds`() =
        assertEquals(
            TransactionError.SpendHasRefunds,
            RefundRules.checkSpendEdit(500, TransactionType.INCOME, listOf(refund(100, "a"))),
        )

    @Test
    fun `spend edit with only deleted refunds passes`() {
        val refunds: List<Transaction> = listOf(refund(100, "a", deleted = true))
        assertNull(RefundRules.checkSpendEdit(1, TransactionType.INCOME, refunds))
    }

    @Test
    fun `order puts the same merchant first ignoring case and spaces`() {
        val a = spend(id = "a", merchant = "Other")
        val b = spend(id = "b", merchant = "  grab ")
        val c = spend(id = "c", merchant = "GRAB")
        val d = spend(id = "d", merchant = null)
        assertEquals(listOf("b", "c", "a", "d"), RefundRules.orderCandidates(listOf(a, b, c, d), " Grab").map { it.id })
    }

    @Test
    fun `order skips blank merchants`() {
        val rows = listOf(spend(id = "a", merchant = " "), spend(id = "b", merchant = "x"))
        assertEquals(listOf("a", "b"), RefundRules.orderCandidates(rows, "  ").map { it.id })
        assertEquals(listOf("a", "b"), RefundRules.orderCandidates(rows, null).map { it.id })
    }

    @Test
    fun `RefundExceedsOriginal toString hides the amount`() =
        assertEquals("RefundExceedsOriginal", TransactionError.RefundExceedsOriginal(1_234).toString())
}
