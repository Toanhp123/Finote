package io.github.toanhp123.finote.ui.settings.accountedit.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.service.CardSummary
import io.github.toanhp123.finote.domain.account.service.cardSummary
import java.time.LocalDate

/** What the edit screen shows of [account] on [today]; null for any type but a credit card. */
fun cardSummaryOf(
    account: Account,
    today: LocalDate,
): CardSummary? = account.takeIf { it.type == AccountType.CREDIT_CARD }?.let { cardSummary(it, today) }
