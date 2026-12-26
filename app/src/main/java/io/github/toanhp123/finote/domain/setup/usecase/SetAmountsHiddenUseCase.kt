package io.github.toanhp123.finote.domain.setup.usecase

import io.github.toanhp123.finote.domain.setup.repository.AmountPrivacyRepository
import javax.inject.Inject

class SetAmountsHiddenUseCase
    @Inject
    constructor(
        private val repository: AmountPrivacyRepository,
    ) {
        operator fun invoke(isHidden: Boolean) = repository.setHidden(isHidden)
    }
