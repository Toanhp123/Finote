package io.github.toanhp123.finote.domain.setup

import io.github.toanhp123.finote.domain.setup.repository.AmountPrivacyRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAmountPrivacyRepository : AmountPrivacyRepository {
    override val isHidden = MutableStateFlow(false)

    override fun setHidden(isHidden: Boolean) {
        this.isHidden.value = isHidden
    }
}
