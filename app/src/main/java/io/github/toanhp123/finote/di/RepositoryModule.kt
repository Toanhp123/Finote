package io.github.toanhp123.finote.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.BalanceCutoffRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.DriftAcknowledgementRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.MergeDismissalRepositoryImpl
import io.github.toanhp123.finote.data.budget.repository.BudgetRepositoryImpl
import io.github.toanhp123.finote.data.budget.repository.NotificationPromptRepositoryImpl
import io.github.toanhp123.finote.data.category.repository.CategoryRepositoryImpl
import io.github.toanhp123.finote.data.category.repository.KeywordRuleRepositoryImpl
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.search.repository.SearchRepositoryImpl
import io.github.toanhp123.finote.data.setup.repository.AmountPrivacyRepositoryImpl
import io.github.toanhp123.finote.data.setup.repository.SetupRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransferPairRepositoryImpl
import io.github.toanhp123.finote.data.trash.repository.TrashRepositoryImpl
import io.github.toanhp123.finote.data.trash.repository.TrashStartRepositoryImpl
import io.github.toanhp123.finote.domain.account.repository.AccountMergeRepository
import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.repository.DriftAcknowledgementRepository
import io.github.toanhp123.finote.domain.account.repository.MergeDismissalRepository
import io.github.toanhp123.finote.domain.budget.repository.BudgetRepository
import io.github.toanhp123.finote.domain.budget.repository.NotificationPromptRepository
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.repository.KeywordRuleRepository
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.setup.repository.AmountPrivacyRepository
import io.github.toanhp123.finote.domain.setup.repository.SetupRepository
import io.github.toanhp123.finote.domain.tag.repository.TagRepository
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.repository.TransferPairRepository
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import io.github.toanhp123.finote.domain.trash.repository.TrashStartRepository

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    fun bindAccountRepository(impl: AccountRepositoryImpl): AccountRepository

    @Binds
    fun bindAccountMergeRepository(impl: AccountMergeRepositoryImpl): AccountMergeRepository

    @Binds
    fun bindBalanceCutoffRepository(impl: BalanceCutoffRepositoryImpl): BalanceCutoffRepository

    @Binds
    fun bindDriftAcknowledgementRepository(impl: DriftAcknowledgementRepositoryImpl): DriftAcknowledgementRepository

    @Binds
    fun bindMergeDismissalRepository(impl: MergeDismissalRepositoryImpl): MergeDismissalRepository

    @Binds
    fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository

    @Binds
    fun bindNotificationPromptRepository(impl: NotificationPromptRepositoryImpl): NotificationPromptRepository

    @Binds
    fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    fun bindKeywordRuleRepository(impl: KeywordRuleRepositoryImpl): KeywordRuleRepository

    @Binds
    fun bindTagRepository(impl: TagRepositoryImpl): TagRepository

    @Binds
    fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    fun bindTransferPairRepository(impl: TransferPairRepositoryImpl): TransferPairRepository

    @Binds
    fun bindSearchRepository(impl: SearchRepositoryImpl): SearchRepository

    @Binds
    fun bindAmountPrivacyRepository(impl: AmountPrivacyRepositoryImpl): AmountPrivacyRepository

    @Binds
    fun bindSetupRepository(impl: SetupRepositoryImpl): SetupRepository

    @Binds
    fun bindRecurringRepository(impl: RecurringRepositoryImpl): RecurringRepository

    @Binds
    fun bindTrashRepository(impl: TrashRepositoryImpl): TrashRepository

    @Binds
    fun bindTrashStartRepository(impl: TrashStartRepositoryImpl): TrashStartRepository

    @Binds
    fun bindTransactionRunner(impl: RoomTransactionRunner): TransactionRunner
}
