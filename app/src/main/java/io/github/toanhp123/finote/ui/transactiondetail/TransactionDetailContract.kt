package io.github.toanhp123.finote.ui.transactiondetail

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.ui.cashentry.SourceText

/** What the detail sheet of one row shows. [opened] is null until the row is read. */
data class TransactionDetailState(
    val hasError: Boolean = false,
    val isVisible: Boolean = true,
    val opened: OpenedTransaction? = null,
    val tags: List<Tag> = emptyList(),
    val accountsById: Map<String, Account> = emptyMap(),
    val categoriesById: Map<String, Category> = emptyMap(),
    val source: SourceText? = null,
) {
    // Names, notes, amounts and notification text must never reach a log or crash report.
    override fun toString() = "TransactionDetailState"
}

sealed interface TransactionDetailIntent {
    data object EditClicked : TransactionDetailIntent

    data object Dismissed : TransactionDetailIntent

    data object RetryClicked : TransactionDetailIntent
}

sealed interface TransactionDetailEffect {
    /** The row is gone: leave. */
    data object Close : TransactionDetailEffect

    data class OpenEditor(
        val key: NavKey,
    ) : TransactionDetailEffect
}
