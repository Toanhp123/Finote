package io.github.toanhp123.finote.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.serialization.Serializable

@Serializable
data object Overview : NavKey

@Serializable
data object Transactions : NavKey

@Serializable
data object Analysis : NavKey

@Serializable
data object Budget : NavKey

@Serializable
data object Settings : NavKey

/**
 * The notification access setup screen. [isFromOnboarding] is true on the first run, when it is the root of the stack,
 * and false when the listener-off banner pushed it on top of another screen.
 */
@Serializable
data class Setup(
    val isFromOnboarding: Boolean,
) : NavKey

/** The recurring plans page, pushed on top of [Settings]. */
@Serializable
data object RecurringSettings : NavKey

/** The plan form ([id] null: a new plan), pushed on top of [RecurringSettings]. */
@Serializable
data class EditRecurring(
    val id: String? = null,
) : NavKey

/** The accounts page (bank groups, archive, reorder), pushed on top of [Settings] or [Overview]. */
@Serializable
data object AccountsSettings : NavKey

/**
 * The account create screen ([id] null) or edit screen, pushed on top of [AccountsSettings].
 */
@Serializable
data class EditAccount(
    val id: String? = null,
) : NavKey

/** The categories page (Expense and Income tabs, hide, reorder), pushed on top of [Settings]. */
@Serializable
data object CategoriesSettings : NavKey

/**
 * The category create screen ([id] null) or edit screen. [parentId] presets the parent of a new subcategory; [type] is
 * the type of a new category (an edit takes the stored type).
 */
@Serializable
data class EditCategory(
    val id: String? = null,
    val type: CategoryType = CategoryType.EXPENSE,
    val parentId: String? = null,
) : NavKey

/** The tag management page, pushed on top of [Settings]. */
@Serializable
data object TagsSettings : NavKey

/** The trash, pushed on top of [Settings]. */
@Serializable
data object TrashSettings : NavKey

/** The auto category rules page (keyword rules), pushed on top of [Settings]. */
@Serializable
data object KeywordRulesSettings : NavKey

/** The keyword rule create screen ([id] null) or edit screen, pushed on top of [KeywordRulesSettings]. */
@Serializable
data class EditKeywordRule(
    val id: String? = null,
) : NavKey

/** The notification capture page, pushed on top of [Settings]. */
@Serializable
data object NotificationCaptureSettings : NavKey

/** The notification log page, pushed on top of [Settings]. Registered only when tools are enabled. */
@Serializable
data object NotificationLogs : NavKey

/** The failed notifications inbox, pushed on top of [Settings]. */
@Serializable
data object FailedInbox : NavKey

/** The booking sheet of the inbox item [itemId], drawn over the inbox. */
@Serializable
data class BookInboxItem(
    val itemId: String,
) : NavKey

/**
 * The cash entry sheet in edit mode for the transaction [id], drawn over the list below it. With
 * [shouldStartOnCategory] it opens on the category page.
 */
@Serializable
data class EditTransaction(
    val id: String,
    val shouldStartOnCategory: Boolean = false,
) : NavKey

/** The read-only sheet of the transaction [id], drawn over the list it was tapped in. */
@Serializable
data class TransactionDetail(
    val id: String,
) : NavKey

/** The cash entry sheet in refund mode for the spend [originalId]: it records a refund of it. */
@Serializable
data class RecordRefund(
    val originalId: String,
) : NavKey

private val ADDABLE_TYPES = setOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

/** The cash entry sheet in create mode, starting with [type]: only an expense, income or transfer is added by hand. */
@Serializable
data class AddTransaction(
    val type: TransactionType,
) : NavKey {
    init {
        require(type in ADDABLE_TYPES) { "$type cannot be added by hand" }
    }
}

/** The budget sheet: create ([id] null) or edit the budget [id], drawn over the [Budget] tab or [Overview]. */
@Serializable
data class EditBudget(
    val id: String? = null,
) : NavKey

/** The net worth screen: total, chart and month list. Pushed on top of [Overview] or [Analysis]. */
@Serializable
data object NetWorth : NavKey

/** What a [ReportList] shows; [ReportList.key] is the category id or the merchant name for three of them. */
@Serializable
enum class ReportListKind {
    CATEGORY,
    UNCATEGORIZED,
    TRANSFER_FEES,
    MERCHANT,
    ALL_SPENDING,
    INCOME_CATEGORY,
    UNCATEGORIZED_INCOME,
}

/**
 * The rows behind one Overview or Reports amount, pushed over that tab. [month] is `yyyy-MM`. [key] is the category id
 * ([ReportListKind.CATEGORY], [ReportListKind.INCOME_CATEGORY]) or the merchant name ([ReportListKind.MERCHANT]) and
 * is null for the other kinds.
 */
@Serializable
data class ReportList(
    val month: String,
    val kind: ReportListKind,
    val key: String? = null,
) : NavKey {
    // A merchant name must never reach a log or crash report.
    override fun toString() = "ReportList(month=$month, kind=$kind)"
}

/** The transaction search screen, pushed on top of [Transactions]. [tagId] opens it with that tag chosen. */
@Serializable
data class Search(
    val tagId: String? = null,
) : NavKey {
    // A search must never reach a log or crash report with its tag.
    override fun toString() = "Search"
}
