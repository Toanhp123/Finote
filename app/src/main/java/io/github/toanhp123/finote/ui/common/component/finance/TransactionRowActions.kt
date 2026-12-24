package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.runtime.Stable
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.service.isOpenable
import io.github.toanhp123.finote.domain.transaction.service.isSwipeable
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource

/**
 * What a list may do with a row. The rules are the domain's: a null means the row has no such gesture.
 * Each call makes a new lambda: a list remembers it, so that its rows can skip.
 */
@Stable
class TransactionRowActions(
    private val onOpenMenu: (id: String, source: MenuSource) -> Unit = { _, _ -> },
    private val onDelete: (id: String, swipe: RowSwipe) -> Unit = { _, _ -> },
) {
    fun longClickOf(
        transaction: Transaction,
        usableAccountIds: Set<String>,
    ): ((MenuSource) -> Unit)? =
        if (transaction.isOpenable(usableAccountIds)) {
            { source -> onOpenMenu(transaction.id, source) }
        } else {
            null
        }

    fun swipeOf(
        transaction: Transaction,
        usableAccountIds: Set<String>,
    ): ((RowSwipe) -> Unit)? =
        if (transaction.isSwipeable(usableAccountIds)) {
            { swipe -> onDelete(transaction.id, swipe) }
        } else {
            null
        }
}
