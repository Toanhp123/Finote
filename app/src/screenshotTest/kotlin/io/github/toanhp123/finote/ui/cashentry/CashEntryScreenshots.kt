package io.github.toanhp123.finote.ui.cashentry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.notification.model.AdjustmentToken
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.TallScreenPreviews
import io.github.toanhp123.finote.ui.cashentry.component.AdjustmentConfirmDialog
import io.github.toanhp123.finote.ui.cashentry.component.CashEntrySaveButton
import io.github.toanhp123.finote.ui.cashentry.component.DeleteConfirmDialog
import io.github.toanhp123.finote.ui.cashentry.component.isSavePinned
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.cashentry.logic.InvalidReason
import io.github.toanhp123.finote.ui.cashentry.logic.ReimbursementChoice
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryKeypadPreview() = SheetOverScrim(keypadState())

// A 640dp window at font scale 2: Save must stay visible under the keypad.
@PreviewTest
@Preview(name = "Large font short", device = "spec:width=360dp,height=640dp", fontScale = 2f)
@Composable
private fun CashEntryKeypadLargeFontShortPreview() = SheetOverScrim(keypadState())

// The same window for a row from a log: the source text makes the keypad page the tallest.
@PreviewTest
@Preview(name = "Large font short from log", device = "spec:width=360dp,height=640dp", fontScale = 2f)
@Composable
private fun CashEntryFromLogLargeFontShortPreview() = SheetOverScrim(fromLogState())

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryCategoryPreview() = SheetOverScrim(keypadState().copy(page = CashEntryPage.CATEGORY))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryDatePreview() = SheetOverScrim(keypadState().copy(page = CashEntryPage.DATE))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryNotePreview() = SheetOverScrim(keypadState().copy(page = CashEntryPage.NOTE, note = "Lunch"))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryTransferPreview() =
    SheetOverScrim(
        keypadState().copy(
            type = TransactionType.TRANSFER,
            accounts = listOf(cash, bank),
            destinationId = bank.id,
            fee = 1_100,
        ),
    )

// One account only, so a transfer has no destination to offer.
@PreviewTest
@Preview(name = "Light", device = TALL_PHONE)
@Composable
private fun CashEntryNoDestinationPreview() =
    SheetOverScrim(keypadState().copy(type = TransactionType.TRANSFER, page = CashEntryPage.DESTINATION))

@PreviewTest
@Preview(name = "Light", device = TALL_PHONE)
@Composable
private fun CashEntryNotPositivePreview() =
    SheetOverScrim(
        keypadState().copy(expression = "10000−45000", result = AmountResult.NotPositive(-35_000)),
    )

@PreviewTest
@Preview(name = "Light", device = TALL_PHONE)
@Composable
private fun CashEntryDivideByZeroPreview() =
    SheetOverScrim(
        keypadState().copy(
            type = TransactionType.INCOME,
            expression = "5000÷0",
            result = AmountResult.Invalid(InvalidReason.DIVIDE_BY_ZERO),
        ),
    )

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryEditExpensePreview() =
    SheetOverScrim(keypadState().copy(isEditing = true, reimbursement = ReimbursementChoice.PENDING))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryEditTransferPreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            type = TransactionType.TRANSFER,
            accounts = listOf(cash, bank),
            destinationId = bank.id,
        ),
    )

// The tallest form: a transfer edited from an auto-paired row, with a note, a fee and two tags. It is taller than
// a CashEntryPreviews window, so it gets a window that shows all of it.
@PreviewTest
@TallScreenPreviews
@Composable
private fun CashEntryEditTransferTagsPreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            isAutoPaired = true,
            type = TransactionType.TRANSFER,
            accounts = listOf(cash, bank),
            destinationId = bank.id,
            fee = 1_100,
            note = "Rent for March",
            tags = tags,
            selectedTagIds = setOf("tag0", "tag1"),
        ),
    )

// The tallest form at 200% in English and Vietnamese: the date row, the selector cells and the Tags cell must wrap
// between words, never inside one.
@PreviewTest
@Preview(name = "English large font", device = "spec:width=360dp,height=1500dp", fontScale = 2f, locale = "en")
@Preview(name = "Vietnamese large font", device = "spec:width=360dp,height=1500dp", fontScale = 2f, locale = "vi")
@Composable
private fun CashEntryEditTransferTagsLargeFontLocalePreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            isAutoPaired = true,
            type = TransactionType.TRANSFER,
            accounts = listOf(cash, bank),
            destinationId = bank.id,
            fee = 1_100,
            note = "Rent for March",
            tags = tags,
            selectedTagIds = setOf("tag0", "tag1"),
        ),
    )

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryTagsEmptyPreview() = SheetOverScrim(keypadState().copy(page = CashEntryPage.TAGS))

// Twelve tags: the list scrolls and the add button stays under it. One is archived and kept by the row.
@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryTagsPreview() =
    SheetOverScrim(
        keypadState().copy(
            page = CashEntryPage.TAGS,
            tags = tags,
            selectedTagIds = setOf("tag1", "tag4"),
            keptTagIds = setOf("tag4"),
        ),
    )

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryDeleteConfirmPreview() =
    SheetOverScrim(keypadState().copy(isEditing = true, isDeleteConfirmOpen = true))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryFromLogPreview() = SheetOverScrim(fromLogState())

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryFromLogNoDatePreview() =
    SheetOverScrim(fromLogState().copy(isDateMissing = true, selectedAccountId = cash.id, archivedAccountName = null))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryFromLogCoveredPreview() =
    SheetOverScrim(fromLogState().copy(selectedAccountId = cash.id, archivedAccountName = null, isCoveredNotice = true))

@PreviewTest
@CashEntryPreviews
@Composable
private fun CashEntryAdjustConfirmPreview() =
    SheetOverScrim(
        fromLogState().copy(
            selectedAccountId = cash.id,
            archivedAccountName = null,
            pendingConfirmation = AdjustmentToken(cash.id, 0, 0),
        ),
    )

// Vietnamese note and tag names with diacritics; labels come from the string resources.
@PreviewTest
@Preview(name = "Vietnamese", device = "spec:width=360dp,height=1000dp", locale = "vi")
@Composable
private fun CashEntryVietnamesePreview() =
    SheetOverScrim(
        keypadState().copy(
            isEditing = true,
            note = "Ăn trưa với đồng nghiệp",
            tags = tags.take(2).mapIndexed { index, tag -> tag.copy(name = listOf("Tết", "Đi chơi")[index]) },
            selectedTagIds = setOf("tag0", "tag1"),
        ),
    )

@Composable
internal fun SheetOverScrim(state: CashEntryState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            FinoteBottomSheet(
                isVisible = true,
                onDismiss = {},
                footer = if (state.isSavePinned) ({ CashEntrySaveButton(state, onIntent = {}) }) else null,
            ) {
                CashEntryScreen(state = state, onIntent = {}, onPageClose = {})
            }
            // Called last, as the route does, so its inline scrim covers the sheet.
            DeleteConfirmDialog(isVisible = state.isDeleteConfirmOpen, onIntent = {})
            AdjustmentConfirmDialog(isVisible = state.pendingConfirmation != null, onIntent = {})
        }
    }
}

// A past date: "today" would read as the word "Today" only on that day and change the image.
internal fun keypadState() =
    CashEntryState(
        date = LocalDate.of(2025, 3, 3),
        isToday = false,
        expression = "20000+15000",
        result = AmountResult.Ok(35_000),
        accounts = listOf(cash),
        selectedAccountId = cash.id,
        categories = categories,
        selectedCategoryIds = mapOf(TransactionType.EXPENSE to "sys_food_coffee"),
    )

// Made-up notification text. No account yet, so the archived account is named under the empty field.
internal fun fromLogState() =
    keypadState().copy(
        expression = "150000",
        result = AmountResult.Ok(150_000),
        selectedAccountId = null,
        note = "Cafe",
        sourceText = SourceText("Card spend", "Payment at Cafe on 03/03/2025 at 08:30:00"),
        archivedAccountName = "Old card",
    )

private val tagNames =
    listOf("Tet", "Travel", "Work", "Family", "Old project", "Gift", "Health", "Car", "Home", "School", "Pets", "Fun")

private val tags =
    tagNames.mapIndexed { index, name ->
        Tag("tag$index", name, PreviewRedArgb, isArchived = index == 4, createdAt = 0, updatedAt = 0, deletedAt = null)
    }

internal val cash =
    Account(
        id = "sys_cash",
        name = "Cash",
        nameKey = "sys_cash",
        type = AccountType.CASH,
        initialBalance = 0,
        currentBalance = 0,
        currency = "VND",
        icon = "payments",
        color = PreviewGreenArgb,
        sortOrder = 0,
        isExcludedFromNetWorth = false,
        isArchived = false,
        isInitialized = false,
        createdAt = 0,
        updatedAt = 0,
        deletedAt = null,
    )

internal val bank = cash.copy(id = "acc_bank", name = "Bank", nameKey = null, icon = "payments", color = PreviewRedArgb)

internal val categories =
    listOf(
        category("sys_food", parentId = null, icon = "restaurant", sortOrder = 0),
        category("sys_food_groceries", parentId = "sys_food", icon = "restaurant", sortOrder = 1),
        category("sys_food_coffee", parentId = "sys_food", icon = "restaurant", sortOrder = 2),
        category("sys_transport", parentId = null, icon = "directions_car", sortOrder = 3),
    )

private fun category(
    key: String,
    parentId: String?,
    icon: String,
    sortOrder: Int,
) = Category(
    id = key,
    name = key,
    nameKey = key,
    icon = icon,
    color = PreviewRedArgb,
    type = CategoryType.EXPENSE,
    parentId = parentId,
    isSystemDefault = true,
    isHidden = false,
    sortOrder = sortOrder,
    createdAt = 0,
    updatedAt = 0,
    deletedAt = null,
)
