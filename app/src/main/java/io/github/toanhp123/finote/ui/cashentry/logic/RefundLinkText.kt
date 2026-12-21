package io.github.toanhp123.finote.ui.cashentry.logic

import android.content.res.Resources
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.RefundLinkUi
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** What the row is called: merchant, else a note, else its category, else "Spend" (spec goal 15). */
fun RefundLinkUi.title(resources: Resources): String =
    merchantName?.takeIf { it.isNotBlank() }
        ?: note.takeIf { it.isNotBlank() }
        ?: categoryName?.let { resources.displayName(it, categoryNameKey) }
        ?: resources.getString(R.string.refund_spend_fallback)

/** "Amount · date" for a subtitle or a link line. [money] comes from `moneyString`, the only way to write an amount. */
fun RefundLinkUi.detail(
    money: String,
    locale: Locale,
): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    return "$money · ${formatMediumDate(date, locale)}"
}
