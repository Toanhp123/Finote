package io.github.toanhp123.finote.domain.search.service

import java.text.Normalizer

/** Turns the text a user typed into an FTS4 match expression and, when it is one number, an amount. */
object SearchText {
    private val token = Regex("""[\p{L}\p{N}]+""")

    // Dot groups or comma groups, never mixed; a plain digit run; then an optional k.
    private val amount = Regex("""(\d+|\d{1,3}(?:\.\d{3})+|\d{1,3}(?:,\d{3})+)([kK])?""")

    /** `"a*" "b*"` for FTS4 `MATCH`, or null when the text holds no letter or digit. */
    fun matchExpression(text: String): String? {
        // The FTS tokenizer folds case and marks but not d-stroke, so fold it here.
        val folded = Normalizer.normalize(text, Normalizer.Form.NFC).replace('đ', 'd').replace('Đ', 'D')
        return token
            .findAll(folded)
            .map { "\"${it.value}*\"" }
            .joinToString(" ")
            .ifEmpty { null }
    }

    /** The whole trimmed text as a VND amount, or null when it is not exactly one positive number. */
    fun amountOf(text: String): Long? {
        val match = amount.matchEntire(text.trim()) ?: return null
        val digits = match.groupValues[1].filter { it.isDigit() }.toLongOrNull()
        val thousands = match.groupValues[2].isNotEmpty()
        // multiplyExact throws on overflow; that means "not an amount".
        val value =
            if (thousands) {
                digits?.let {
                    runCatching {
                        Math.multiplyExact(
                            it,
                            1_000L,
                        )
                    }.getOrNull()
                }
            } else {
                digits
            }
        return value?.takeIf { it > 0 }
    }
}
