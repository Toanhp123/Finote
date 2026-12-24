package io.github.toanhp123.finote.ui.transactions.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon

/** The icon of the [category], or of the type of a [transaction] without one. The title beside it says the name. */
@Composable
fun TransactionIcon(
    transaction: Transaction,
    category: Category?,
) {
    CategoryIcon(
        iconRes = category?.let { iconRes(it.icon) } ?: transaction.type.fallbackIcon(),
        colorArgb = category?.color ?: FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        contentDescription = null,
    )
}
