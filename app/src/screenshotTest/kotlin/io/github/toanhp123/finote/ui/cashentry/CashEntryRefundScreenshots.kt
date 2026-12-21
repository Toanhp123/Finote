package io.github.toanhp123.finote.ui.cashentry

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.transaction.model.TransactionEdit
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.cashentry.logic.toEdit
import io.github.toanhp123.finote.ui.cashentry.logic.toFields

// The refund states of the sheet. Made-up merchants and amounts; a past date keeps the images stable.

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryRefundModePreview() = SheetOverScrim(refundModeState())

// An edited spend with room left: the record action and the refunded total.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntrySpendWithRefundsPreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            storedType = TransactionType.EXPENSE,
            storedAmount = 35_000,
            linkedRefunds = listOf(refundRow("r1", 10_000)),
            refundedTotal = 10_000,
        ),
    )

// The same spend after an edit: the record action waits for Save and says so.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntrySpendWithRefundsDirtyPreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            storedType = TransactionType.EXPENSE,
            storedAmount = 40_000,
            linkedRefunds = listOf(refundRow("r1", 10_000)),
            refundedTotal = 10_000,
            loadedEdit = loadedEditOf(keypadState()),
        ),
    )

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryMarkRefundPreview() =
    SheetOverScrim(
        keypadState().copy(
            type = TransactionType.INCOME,
            isEditing = true,
            storedType = TransactionType.INCOME,
            storedAmount = 35_000,
        ),
    )

// The edit of a linked refund: the "Refund" label, the trash button, an amount in income style, a read-only category.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryEditRefundLinkedPreview() = SheetOverScrim(editRefundState().copy(refundLink = original))

// The original sits on an archived account: its line is a plain read-only field, with no chevron.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryEditRefundLinkedUnusablePreview() =
    SheetOverScrim(editRefundState().copy(refundLink = refundRow("o1", 120_000, accountId = "archived")))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryEditRefundUnlinkedPreview() = SheetOverScrim(editRefundState())

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryFromLogRefundPreview() =
    SheetOverScrim(fromLogState().copy(type = TransactionType.REFUND, selectedCategoryIds = refundCategory))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryRefundPickerLoadingPreview() = SheetOverScrim(pickerState().copy(refundCandidates = null))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryRefundPickerPreview() =
    SheetOverScrim(
        pickerState().copy(
            refundCandidates = listOf(original, refundRow("o2", 55_000, merchant = null, note = "Lunch")),
        ),
    )

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryRefundListPreview() =
    SheetOverScrim(
        keypadState().copy(
            page = CashEntryPage.REFUND_LIST,
            isEditing = true,
            storedType = TransactionType.EXPENSE,
            storedAmount = 135_000,
            linkedRefunds = listOf(refundRow("r1", 10_000), refundRow("r2", 25_000, merchant = null, note = "")),
            refundedTotal = 35_000,
        ),
    )

// The second refund sits on an archived account: its row has no chevron and does not open.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryRefundListUnusablePreview() =
    SheetOverScrim(
        keypadState().copy(
            page = CashEntryPage.REFUND_LIST,
            isEditing = true,
            storedType = TransactionType.EXPENSE,
            storedAmount = 135_000,
            linkedRefunds =
                listOf(
                    refundRow("r1", 10_000),
                    refundRow("r2", 25_000, merchant = null, note = "", accountId = "archived"),
                ),
            refundedTotal = 35_000,
        ),
    )

// A stored row that differs from the form in its note, so the form has unsaved changes.
private fun loadedEditOf(state: CashEntryState): TransactionEdit? =
    state.toFields()?.let { state.toEdit(it).copy(note = "Stored note") }

private val refundCategory = mapOf(TransactionType.REFUND to "sys_food_coffee")

private val original = refundRow("o1", 120_000)

private fun refundRow(
    id: String,
    amount: Long,
    merchant: String? = "Highlands",
    note: String = "",
    accountId: String = cash.id,
) = RefundLinkUi(id, amount, 1_741_003_200_000, merchant, note, "sys_food_coffee", "sys_food_coffee", accountId)

private fun refundModeState() =
    keypadState().copy(
        type = TransactionType.REFUND,
        isRefundMode = true,
        expression = "120000",
        result = AmountResult.Ok(120_000),
        selectedCategoryIds = refundCategory,
        refundLink = original,
        refundLinkId = original.id,
    )

private fun editRefundState() =
    keypadState().copy(
        type = TransactionType.REFUND,
        isEditing = true,
        storedType = TransactionType.REFUND,
        storedAmount = 35_000,
        selectedCategoryIds = refundCategory,
    )

private fun pickerState() =
    keypadState().copy(
        type = TransactionType.INCOME,
        isEditing = true,
        storedType = TransactionType.INCOME,
        storedAmount = 35_000,
        page = CashEntryPage.REFUND_PICKER,
    )
