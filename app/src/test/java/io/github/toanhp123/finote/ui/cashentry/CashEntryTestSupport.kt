package io.github.toanhp123.finote.ui.cashentry

import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveUsableAccountsUseCase
import io.github.toanhp123.finote.domain.category.repository.KeywordRuleRepository
import io.github.toanhp123.finote.domain.category.usecase.ApplyRuleToPastUseCase
import io.github.toanhp123.finote.domain.category.usecase.CountRuleMatchesUseCase
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeKeywordRuleRepository
import io.github.toanhp123.finote.domain.category.usecase.FindRenamingRuleUseCase
import io.github.toanhp123.finote.domain.category.usecase.FindUserKeywordRuleUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.SaveKeywordRuleUseCase
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.notification.repository.FailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.BookInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.FakeFailedInboxRepository
import io.github.toanhp123.finote.domain.notification.usecase.GetInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.GetInboxPrefillUseCase
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.repository.TransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.AddManualTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.GetLastManualChoicesUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetLinkedRefundsUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetRefundCandidatesUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.IsAutoPairedUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.RecordRefundUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UpdateTransactionUseCase
import io.github.toanhp123.finote.ui.cashentry.logic.CashEntryStartReader
import io.github.toanhp123.finote.ui.cashentry.logic.RefundActions
import io.github.toanhp123.finote.ui.cashentry.logic.RuleOfferActions
import java.time.Clock

/**
 * A [CashEntryViewModel] over fakes, as Hilt would build it. [transactionId] null adds, otherwise edits that row.
 * [startType] is the type an add starts with; an edit takes the row's.
 */
@Suppress("LongParameterList") // why: one fake per repository the view model reads; tests pass only the ones they set
internal fun cashEntryViewModel(
    transactionId: String?,
    accounts: FakeAccountRepository,
    categories: FakeCategoryRepository,
    transactions: TransactionRepository,
    clock: Clock,
    pairs: TransferPairRepository = FakeTransferPairRepository(FakeTransactionRepository()),
    rules: KeywordRuleRepository = FakeKeywordRuleRepository(),
    tags: TagRepository = FakeTagRepository(),
    startType: TransactionType? = null,
    refundOriginalId: String? = null,
): CashEntryViewModel =
    CashEntryFakes(accounts, categories, transactions, pairs, FakeFailedInboxRepository(), rules, tags)
        .viewModel(transactionId, null, startType, clock, refundOriginalId)

/** A [CashEntryViewModel] in from-log mode: it books inbox item [inboxItemId] of [inbox]. */
@Suppress("LongParameterList") // why: one fake per repository the view model reads; tests pass only the ones they set
internal fun fromLogViewModel(
    inboxItemId: String,
    inbox: FailedInboxRepository,
    accounts: FakeAccountRepository,
    categories: FakeCategoryRepository,
    transactions: TransactionRepository,
    clock: Clock,
    rules: KeywordRuleRepository = FakeKeywordRuleRepository(),
    tags: TagRepository = FakeTagRepository(),
    startType: TransactionType? = null,
): CashEntryViewModel =
    CashEntryFakes(
        accounts,
        categories,
        transactions,
        FakeTransferPairRepository(FakeTransactionRepository()),
        inbox,
        rules,
        tags,
    ).viewModel(null, inboxItemId, startType, clock, null)

@Suppress("LongParameterList") // why: one fake per repository the view model reads, as in the builders above
private class CashEntryFakes(
    private val accounts: FakeAccountRepository,
    private val categories: FakeCategoryRepository,
    private val transactions: TransactionRepository,
    private val pairs: TransferPairRepository,
    private val inbox: FailedInboxRepository,
    private val rules: KeywordRuleRepository = FakeKeywordRuleRepository(),
    private val tags: TagRepository = FakeTagRepository(),
) {
    fun viewModel(
        transactionId: String?,
        inboxItemId: String?,
        startType: TransactionType?,
        clock: Clock,
        refundOriginalId: String?,
    ): CashEntryViewModel {
        val runner = FakeTransactionRunner()
        val add = AddTransactionUseCase(transactions, tags, runner, clock)
        return CashEntryViewModel(
            transactionId,
            inboxItemId,
            startType,
            refundOriginalId,
            ObserveUsableAccountsUseCase(ObserveAccountsUseCase(accounts)),
            ObserveCategoriesUseCase(categories),
            ObserveTagsUseCase(tags),
            SaveTagUseCase(tags, runner, clock),
            CashEntryStartReader(
                GetLastManualChoicesUseCase(transactions),
                GetTransactionUseCase(transactions),
                IsAutoPairedUseCase(pairs),
                GetInboxItemUseCase(inbox),
                GetInboxPrefillUseCase(inbox, accounts, rules, categories),
                GetTransactionTagIdsUseCase(tags),
                GetLinkedRefundsUseCase(transactions),
            ),
            AddManualTransactionUseCase(add, clock),
            UpdateTransactionUseCase(transactions, tags, runner, clock),
            DeleteTransactionUseCase(transactions, runner, clock),
            UnpairTransferUseCase(transactions, pairs, runner, clock),
            BookInboxItemUseCase(inbox, tags, runner, clock),
            DismissInboxItemUseCase(inbox),
            RuleOfferActions(
                SaveKeywordRuleUseCase(rules, categories, runner, clock),
                FindUserKeywordRuleUseCase(rules, categories),
                FindRenamingRuleUseCase(rules, categories),
                CountRuleMatchesUseCase(rules, categories),
                ApplyRuleToPastUseCase(rules, categories, runner),
            ),
            RefundActions(
                GetRefundCandidatesUseCase(transactions),
                RecordRefundUseCase(runner, transactions, add, clock),
                clock,
            ),
            clock,
            isDebuggable = true,
        )
    }
}
