package io.github.toanhp123.finote.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.toanhp123.finote.domain.recurring.port.RecurringNotifier
import io.github.toanhp123.finote.domain.recurring.port.RecurringScheduler
import io.github.toanhp123.finote.ui.common.notification.AndroidRecurringNotifier
import io.github.toanhp123.finote.work.WorkRecurringScheduler

@Module
@InstallIn(SingletonComponent::class)
interface RecurringModule {
    @Binds
    fun bindRecurringNotifier(impl: AndroidRecurringNotifier): RecurringNotifier

    @Binds
    fun bindRecurringScheduler(impl: WorkRecurringScheduler): RecurringScheduler
}
