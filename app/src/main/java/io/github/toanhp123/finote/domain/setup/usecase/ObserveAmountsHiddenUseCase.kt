package io.github.toanhp123.finote.domain.setup.usecase

import io.github.toanhp123.finote.domain.setup.repository.AmountPrivacyRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class ObserveAmountsHiddenUseCase
    @Inject
    constructor(
        private val repository: AmountPrivacyRepository,
    ) {
        operator fun invoke(): StateFlow<Boolean> = repository.isHidden
    }
