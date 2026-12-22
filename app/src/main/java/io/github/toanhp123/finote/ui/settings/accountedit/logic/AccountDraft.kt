package io.github.toanhp123.finote.ui.settings.accountedit.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.ui.common.format.balanceFromInput
import io.github.toanhp123.finote.ui.common.format.inputFromBalance
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb

/**
 * The fields the edit screen owns until Save. [startBalance] is signed VND (a card in debt is negative); null is an
 * empty field. [creditLimit], [statementDay] and [dueDay] are set on a credit card only.
 */
data class AccountDraft(
    val name: String,
    val type: AccountType,
    val icon: String,
    val color: Int,
    val isExcludedFromNetWorth: Boolean,
    val bankPackageName: String?,
    val startBalance: Long?,
    val creditLimit: Long?,
    val statementDay: Int?,
    val dueDay: Int?,
) {
    // The start balance and the limit stay out of logs and crash reports.
    override fun toString() = "AccountDraft(type=$type)"
}

/** What the create screen starts with. The color is the first one the picker offers, so one is always picked. */
val NewAccountDraft =
    AccountDraft(
        name = "",
        type = AccountType.BANK,
        icon = "payments",
        color = CategoryPaletteArgb.first(),
        isExcludedFromNetWorth = false,
        bankPackageName = null,
        startBalance = null,
        creditLimit = null,
        statementDay = null,
        dueDay = null,
    )

fun Account.toDraft() =
    AccountDraft(
        name = name,
        type = type,
        icon = icon,
        color = color,
        isExcludedFromNetWorth = isExcludedFromNetWorth,
        bankPackageName = bankPackageName,
        startBalance = initialBalance,
        creditLimit = creditLimit,
        statementDay = statementDay,
        dueDay = dueDay,
    )

fun AccountDraft.isDirtyAgainst(stored: Account): Boolean = this != stored.toDraft()

/**
 * The account to save. With a [base] only the display fields, the card fields and a first bank app change: type, an
 * existing bank app, balances and flags stay. Without one it is a new account that the create use case stamps.
 */
fun AccountDraft.toAccount(
    base: Account?,
    id: String,
): Account {
    val trimmed = name.trim()
    return base?.copy(
        name = trimmed,
        icon = icon,
        color = color,
        isExcludedFromNetWorth = isExcludedFromNetWorth,
        bankPackageName = base.bankPackageName ?: bankPackageName,
        creditLimit = creditLimit,
        statementDay = statementDay,
        dueDay = dueDay,
    ) ?: Account(
        id = id,
        name = trimmed,
        type = type,
        initialBalance = startBalance ?: 0L,
        currentBalance = startBalance ?: 0L,
        currency = "VND",
        icon = icon,
        color = color,
        sortOrder = 0,
        isExcludedFromNetWorth = isExcludedFromNetWorth,
        isArchived = false,
        isInitialized = false,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
        bankPackageName = bankPackageName,
        creditLimit = creditLimit,
        statementDay = statementDay,
        dueDay = dueDay,
    )
}

/**
 * The start to send to Save: only a provisional start that the user changed since the draft was filled ([loadedStart]);
 * null leaves the stored start alone. The stored start is no yardstick: a booking re-derives it while provisional.
 */
fun AccountDraft.startToSave(
    stored: Account,
    loadedStart: Long?,
): Long? = startBalance?.takeIf { !stored.isInitialized && it != loadedStart }

/** Picks [type] for a new account. The number in the start field stays: it turns into or out of a debt. */
fun AccountDraft.withType(type: AccountType): AccountDraft =
    copy(type = type, startBalance = startBalance?.let { balanceFromInput(inputFromBalance(it, this.type), type) })

/**
 * Applies the locks to a field change: [previous] is the draft before it. An existing account keeps its type, its bank
 * app once set, and a fixed start. A cash account never has a bank app, and only a new card keeps the card fields.
 */
fun AccountDraft.lockedBy(
    stored: Account?,
    previous: AccountDraft,
): AccountDraft =
    if (stored == null) {
        val isCard = type == AccountType.CREDIT_CARD
        copy(
            bankPackageName = bankPackageName.takeIf { type != AccountType.CASH },
            creditLimit = creditLimit.takeIf { isCard },
            statementDay = statementDay.takeIf { isCard },
            dueDay = dueDay.takeIf { isCard },
        )
    } else {
        copy(
            type = previous.type,
            bankPackageName = stored.bankPackageName ?: bankPackageName.takeIf { previous.type != AccountType.CASH },
            startBalance = if (stored.isInitialized) previous.startBalance else startBalance,
        )
    }
