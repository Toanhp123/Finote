package io.github.toanhp123.finote.data.notification.mapper

import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.model.ParsedFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationLogMapperTest {
    @Test
    fun `log mapper round trips availableCredit`() {
        val parsed = ParsedFields(100_000L, TransactionType.EXPENSE, "1234", null, null, null, 4_900_000L)
        val log =
            NotificationLog("a", "com.test.bank", null, "t", "c", "h", 1L, 2L, NotificationStatus.PENDING, null)
                .copy(parsed = parsed)

        val entity = log.toEntity()

        assertEquals(4_900_000L, entity.parsedAvailableCredit)
        assertEquals(parsed, entity.toDomain().parsed)
    }
}
