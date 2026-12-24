package io.github.toanhp123.finote.ui.settings.accountactions

import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import java.time.LocalDate

/** The row (or ⋮) a menu opens from. Not saved: a rotation closes the menu. */
data class AccountMenuRequest(
    val accountId: String,
    val source: MenuSource,
)

/** [accounts] is null until the first read. [openedId] is the account of the sheet. */
data class AccountActionsState(
    val today: LocalDate,
    val accounts: List<Account>? = null,
    val hasError: Boolean = false,
    val openedId: String? = null,
    val identifiers: List<AccountIdentifier> = emptyList(),
    val bankNames: Map<String, String> = emptyMap(),
    val question: AccountQuestion? = null,
) {
    // Names, balances and masked numbers stay out of logs and crash reports.
    override fun toString() = "AccountActionsState(hasError=$hasError)"
}

/** A question about the account it was opened for, by id, whatever the sheet shows. */
sealed interface AccountQuestion {
    val accountId: String

    data class Reconcile(
        override val accountId: String,
    ) : AccountQuestion

    data class MergeTarget(
        override val accountId: String,
        val targets: List<Account>,
    ) : AccountQuestion {
        override fun toString() = "MergeTarget(accountId=$accountId, targets=${targets.size})"
    }

    data class Merge(
        val question: MergeQuestion,
    ) : AccountQuestion {
        override val accountId get() = question.source.id
    }

    /** [trashableCount] is what the dialog offers to trash; [shouldTrash] is the ticked option. */
    data class Ignore(
        override val accountId: String,
        val trashableCount: Int,
        val shouldTrash: Boolean = false,
    ) : AccountQuestion

    data class Delete(
        override val accountId: String,
    ) : AccountQuestion
}

sealed interface AccountActionsIntent {
    data class Opened(
        val id: String,
    ) : AccountActionsIntent

    data object SheetDismissed : AccountActionsIntent

    data class MenuRequested(
        val id: String,
    ) : AccountActionsIntent

    data class ActionPicked(
        val id: String,
        val action: AccountAction,
    ) : AccountActionsIntent

    data class MergeSuggested(
        val sourceId: String,
        val targetId: String,
    ) : AccountActionsIntent

    data object ViewTransactionsClicked : AccountActionsIntent

    /** The user left the rows for something else (reorder mode, a new account). */
    data object ListLeft : AccountActionsIntent

    data class ReconcileSubmitted(
        val actual: Long,
    ) : AccountActionsIntent {
        // The typed balance stays out of logs and crash reports.
        override fun toString() = "ReconcileSubmitted"
    }

    data class MergeTargetPicked(
        val targetId: String,
    ) : AccountActionsIntent

    data class TrashToggled(
        val isChecked: Boolean,
    ) : AccountActionsIntent

    /** Yes to the open Merge, Ignore or Delete question. */
    data object Confirmed : AccountActionsIntent

    data object QuestionDismissed : AccountActionsIntent

    data object RetryClicked : AccountActionsIntent

    data object Resumed : AccountActionsIntent
}

enum class AccountDone { STARRED, ARCHIVED, UNARCHIVED, IGNORED, FOLLOWED, DELETED, MERGED }

sealed interface AccountActionsEffect {
    data class OpenEditor(
        val id: String,
    ) : AccountActionsEffect

    data class OpenTransactions(
        val id: String,
    ) : AccountActionsEffect

    /** [isStarLost]: there was a primary account before this action and there is none now. */
    data class ShowDone(
        val done: AccountDone,
        val account: Account,
        val isStarLost: Boolean,
    ) : AccountActionsEffect {
        // The account stays out of logs and crash reports.
        override fun toString() = "ShowDone(done=$done)"
    }

    data class ShowError(
        val error: AccountError,
    ) : AccountActionsEffect

    data object ShowReconcileFailed : AccountActionsEffect

    data object ShowStorageFailed : AccountActionsEffect

    data object ShowGone : AccountActionsEffect

    /** The read a menu waited for failed: the page drops its menu request and shows the load error. */
    data object MenuFailed : AccountActionsEffect
}
