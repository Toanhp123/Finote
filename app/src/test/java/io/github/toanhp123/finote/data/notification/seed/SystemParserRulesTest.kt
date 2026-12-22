package io.github.toanhp123.finote.data.notification.seed

import io.github.toanhp123.finote.data.notification.mapper.toDomain
import io.github.toanhp123.finote.domain.notification.model.ParseResult
import io.github.toanhp123.finote.domain.notification.model.ParsedFields
import io.github.toanhp123.finote.domain.notification.service.parseNotification
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TCB = "vn.com.techcombank.bb.app"
private const val ABROAD_TITLE = "- KRW 11,111/VND 1,111,111"
private const val ABROAD_CONTENT =
    "1% Foreign Transaction Fee (Conditions Apply)\nCredit card: 1 .... .... 1111\n" +
        "Converted amount: VND 1,111,111\nAvailable limit: VND 111,111\n" +
        "Payment at (JOO)SAMPLESIKDANG on 11/11/1111 at 11:11:11"
private const val VND_CONTENT =
    "Credit card: 4 .... .... 2468\nAvailable limit: VND 9,950,000\n" +
        "Payment at SAMPLE MERCHANT on 06/11/2026 at 23:06:40"

class SystemParserRulesTest {
    @Test
    fun `account types`() {
        val cards = setOf("mb_card_v1", "tcb_card_v1", "tcb_card_alert_v1")
        SystemParserRules.forEach { rule ->
            val expected =
                when {
                    rule.id.startsWith("momo_") -> "WALLET"
                    rule.id in cards -> "CREDIT_CARD"
                    else -> null
                }
            assertEquals(rule.id, expected, rule.accountType)
        }
        assertEquals(cards, SystemParserRules.filter { it.accountType == "CREDIT_CARD" }.map { it.id }.toSet())
    }

    private fun parse(
        title: String,
        content: String,
        packageName: String = TCB,
    ) = parseNotification(
        title,
        content,
        SystemParserRules.filter { it.packageName == packageName }.mapNotNull { it.toDomain() },
    )

    @Test
    fun `tcb card alert foreign push parses sign amount mask available merchant`() {
        val expected =
            ParseResult.Parsed(
                "tcb_card_alert_v1",
                ParsedFields(
                    amount = 1_111_111L,
                    type = TransactionType.EXPENSE,
                    accountMask = "1111",
                    postBalance = null,
                    merchant = "(JOO)SAMPLESIKDANG",
                    note = null,
                    availableCredit = 111_111L,
                ),
            )

        assertEquals(expected, parse(ABROAD_TITLE, ABROAD_CONTENT))
    }

    @Test
    fun `tcb card alert vnd push parses`() {
        val expected =
            ParseResult.Parsed(
                "tcb_card_alert_v1",
                ParsedFields(50_000L, TransactionType.EXPENSE, "2468", null, "SAMPLE MERCHANT", null, 9_950_000L),
            )

        assertEquals(expected, parse("- VND 50,000", VND_CONTENT))
    }

    @Test
    fun `tcb card alert payoff push parses as income without merchant`() {
        val content =
            "Card number: 4 .... .... 2468\nAvailable limit: VND 10,450,000\n" +
                "Paying off credit card balance on 07/11/2026"
        val expected =
            ParseResult.Parsed(
                "tcb_card_alert_v1",
                ParsedFields(500_000L, TransactionType.INCOME, "2468", null, null, null, 10_450_000L),
            )

        assertEquals(expected, parse("+ VND 500,000", content))
    }

    @Test
    fun `tcb card alert without the VND part does not match`() {
        assertEquals(ParseResult.NoMatch, parse("- KRW 11,111", ABROAD_CONTENT))
    }

    @Test
    fun `tcb card alert with a cut or folded text does not match`() {
        val cut =
            listOf(
                "- VND 50,000" to "Credit card: 4 .... .... 2468\nAvailable limit: VND 9,950,0…",
                "- VND 50,000" to "Credit card: 4 .... .... 2468…",
                "- VND 50,000" to VND_CONTENT.replace('\n', ' '),
                "- VND 50,0…" to VND_CONTENT,
                "- VND 50,0..." to VND_CONTENT,
                "- VND 1,250,..." to VND_CONTENT,
                "- VND 50,000" to "Credit card: 4 .... .... 2468\nAvailable limit: VND 9,950,0...",
                "- VND 50,000" to "Credit card: 4 .... .... 2468\nAvailable limit: VND 9,950,0",
            )

        val matched = cut.indices.filter { parse(cut[it].first, cut[it].second) != ParseResult.NoMatch }

        assertEquals(emptyList<Int>(), matched)
    }

    private fun cardPayment(merchantLine: String): ParsedFields {
        val content = "Credit card: 4 .... .... 2468\nAvailable limit: VND 9,950,000\n$merchantLine"
        return (parse("- VND 50,000", content) as ParseResult.Parsed).fields
    }

    @Test
    fun `tcb card alert drops a cut merchant and keeps the money`() {
        val expected = ParsedFields(50_000L, TransactionType.EXPENSE, "2468", null, null, null, 9_950_000L)
        val lines =
            listOf(
                "Payment at SAMPLE MERCH…",
                "Payment at SAMPLE MER...",
                "Payment at SAMPLE MER... ",
                "Payment at SAMPLE MERCHANT on 06/11/20...",
            )

        lines.forEach { assertEquals(expected, cardPayment(it)) }
    }

    @Test
    fun `tcb card alert keeps a merchant name with a single dot`() {
        val line = "Payment at ST. SAMPLE.VN on 06/11/2026 at 23:06:40"

        assertEquals("ST. SAMPLE.VN", cardPayment(line).merchant)
    }

    private val oldCardText =
        "Thẻ tín dụng Techcombank Visa Platinum (...3456) hoàn tiền: +450,000 VND từ LOTTE CINEMA " +
            "lúc 06/11/2026 20:00:00. Hạn mức khả dụng: 46,000,000 VND."

    private fun fieldsOf(
        content: String,
        packageName: String = TCB,
    ) = (parse("Bank", content, packageName) as ParseResult.Parsed).fields

    @Test
    fun `old tcb card refund sample still books REFUND`() {
        assertEquals(TransactionType.REFUND, fieldsOf(oldCardText).type)
    }

    @Test
    fun `old tcb card fills available`() {
        assertEquals(46_000_000L, fieldsOf(oldCardText).availableCredit)
    }

    @Test
    fun `mb card fills available`() {
        val text =
            "The tin dung MB Visa 472074...1234 GD thanh cong: -320.000 VND tai LOTTE MART. " +
                "Han muc con lai: 24.680.000 VND."

        assertEquals(24_680_000L, fieldsOf(text, "com.mbmobile").availableCredit)
    }
}
