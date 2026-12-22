package io.github.toanhp123.finote.ui.settings.accountedit.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.model.BankApp
import io.github.toanhp123.finote.ui.common.component.control.ColorPicker
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.component.control.FinoteSwitchRow
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextField
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.format.GroupedDigitsTransformation
import io.github.toanhp123.finote.ui.common.format.balanceFromInput
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.format.inputFromBalance
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accountedit.logic.AccountDraft
import io.github.toanhp123.finote.ui.settings.accountedit.logic.labelRes
import io.github.toanhp123.finote.ui.settings.accountedit.logic.parseStartBalance
import io.github.toanhp123.finote.ui.settings.accountedit.logic.withType

private const val NAME_MAX_LENGTH = 40

/** The icons an account may take. A name outside the list is shown as is; picking replaces it. */
private val AccountIcons =
    listOf("payments", "work", "home", "storefront", "shopping_bag", "trending_up", "card_giftcard", "stars")

private val CreatableTypes =
    listOf(AccountType.BANK, AccountType.WALLET, AccountType.CASH, AccountType.SAVINGS, AccountType.CREDIT_CARD)

/**
 * The fields of an account that the user edits. [stored] is null in create mode. The type picker shows in create mode
 * only; the bank app picker never for cash and as a locked row once a bank app is stored; the start balance field in
 * create mode and while the stored start is still provisional. A credit card adds its [CardSection].
 */
@Composable
fun AccountFormSection(
    draft: AccountDraft,
    stored: Account?,
    bankApps: List<BankApp>,
    onDraftChange: (AccountDraft) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        // A seeded account shows its localized name until the user types; an untouched field keeps the stored name.
        val seeded = stored?.takeIf { it.nameKey != null && draft.name == it.name }
        FinoteTextField(
            value = seeded?.let { displayName(it.name, it.nameKey) } ?: draft.name,
            onValueChange = { onDraftChange(draft.copy(name = it)) },
            label = stringResource(R.string.account_edit_name),
            modifier = Modifier.fillMaxWidth(),
            maxLength = NAME_MAX_LENGTH,
        )
        if (stored == null) {
            // Four labels do not fit one row at a large font: chips wrap whole instead of breaking mid-word.
            Labeled(R.string.account_edit_type) {
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                ) {
                    CreatableTypes.forEach { type ->
                        FinoteChip(
                            text = stringResource(type.labelRes()),
                            selected = draft.type == type,
                            onClick = { onDraftChange(draft.withType(type)) },
                        )
                    }
                }
            }
        }
        Labeled(R.string.account_edit_icon) { IconPicker(draft.icon) { onDraftChange(draft.copy(icon = it)) } }
        Labeled(R.string.account_edit_color) {
            ColorPicker(draft.color, onPick = { onDraftChange(draft.copy(color = it)) })
        }
        if (draft.type != AccountType.CASH) BankAppPicker(draft, stored, bankApps, onDraftChange)
        if (stored == null || !stored.isInitialized) {
            StartBalanceField(draft, isNew = stored == null, onDraftChange = onDraftChange)
        }
        if (draft.type == AccountType.CREDIT_CARD) CardSection(draft, onDraftChange)
        FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
            FinoteSwitchRow(
                title = stringResource(R.string.account_edit_exclude),
                checked = draft.isExcludedFromNetWorth,
                onCheckedChange = { onDraftChange(draft.copy(isExcludedFromNetWorth = it)) },
            )
        }
    }
}

@Composable
private fun Labeled(
    @StringRes labelRes: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        Text(
            text = stringResource(labelRes),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.fieldLabel,
        )
        content()
    }
}

@Composable
private fun StartBalanceField(
    draft: AccountDraft,
    isNew: Boolean,
    onDraftChange: (AccountDraft) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    // A card asks for its debt as a positive number; the draft stays signed.
    val labelRes =
        when {
            draft.type != AccountType.CREDIT_CARD -> R.string.account_edit_start_balance
            isNew -> R.string.account_edit_debt_now
            else -> R.string.account_edit_debt_start
        }
    FinoteTextField(
        value = draft.startBalance?.let { inputFromBalance(it, draft.type).toString() }.orEmpty(),
        onValueChange = { text ->
            val typed = parseStartBalance(text)?.let { balanceFromInput(it, draft.type) }
            onDraftChange(draft.copy(startBalance = typed))
        },
        label = stringResource(labelRes),
        modifier = Modifier.fillMaxWidth(),
        // Empty means unknown only for a bank app account; elsewhere it means 0, so no hint.
        placeholder = if (draft.bankPackageName != null) stringResource(R.string.account_edit_start_hint) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = remember(locale) { GroupedDigitsTransformation(locale) },
    )
}

@Composable
private fun BankAppPicker(
    draft: AccountDraft,
    stored: Account?,
    bankApps: List<BankApp>,
    onDraftChange: (AccountDraft) -> Unit,
) {
    val lockedPackage = stored?.bankPackageName
    Labeled(R.string.account_edit_bank_app) {
        if (lockedPackage != null) {
            FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
                FinoteListRow(
                    title = bankApps.firstOrNull { it.packageName == lockedPackage }?.bankName ?: lockedPackage,
                    subtitle = stringResource(R.string.account_edit_bank_locked),
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
            ) {
                FinoteChip(
                    text = stringResource(R.string.account_edit_bank_none),
                    selected = draft.bankPackageName == null,
                    onClick = { onDraftChange(draft.copy(bankPackageName = null)) },
                )
                bankApps.forEach { app ->
                    FinoteChip(
                        text = app.bankName,
                        selected = draft.bankPackageName == app.packageName,
                        onClick = { onDraftChange(draft.copy(bankPackageName = app.packageName)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun IconPicker(
    selected: String,
    onPick: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        AccountIcons.forEachIndexed { index, name ->
            val description = stringResource(R.string.account_edit_icon_cd, index + 1)
            val isSelected = name == selected
            val scheme = FinoteTheme.scheme
            Box(
                modifier =
                    Modifier
                        .size(FinoteTheme.sizes.touchTarget)
                        .clip(FinoteTheme.shapes.sm)
                        .background(if (isSelected) scheme.primaryContainer else FinoteTheme.colors.card)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onPick(name) })
                        .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes(name)),
                    contentDescription = null,
                    modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                    tint = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
                )
            }
        }
    }
}
