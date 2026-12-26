package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.display.FinoteSectionHeading
import io.github.toanhp123.finote.ui.common.component.display.SectionAction
import io.github.toanhp123.finote.ui.common.component.layout.escapeSidePadding
import io.github.toanhp123.finote.ui.common.format.GROUP_KEY_PREFIX
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.logic.AccountTile

/**
 * The accounts as cards in a row, under a heading whose link opens the accounts page, and under them the net worth row.
 * Without a tile there is no heading and no row of cards: only net worth, which follows [netWorth] alone.
 * [modifier] must pad `spacing.lg` at each side: the row of cards reaches past it, so cards scroll off the screen edge.
 */
@Composable
fun AccountsBlock(
    tiles: List<AccountTile>,
    netWorth: NetWorthCardUi,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
        if (tiles.isNotEmpty()) AccountCards(tiles, onIntent)
        NetWorthRow(netWorth, onClick = { onIntent(OverviewIntent.NetWorthClicked) })
    }
}

@Composable
private fun AccountCards(
    tiles: List<AccountTile>,
    onIntent: (OverviewIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
        FinoteSectionHeading(
            title = stringResource(R.string.settings_accounts_title),
            action =
                SectionAction(stringResource(R.string.overview_view_all)) { onIntent(OverviewIntent.AccountsClicked) },
        )
        val side = FinoteTheme.spacing.lg
        val fontScale = LocalDensity.current.fontScale
        val hasDetailLine = tiles.any { it.hasDetail }
        BoxWithConstraints {
            // Wider with the font, but never past the block: the screen less both side margins.
            val width = minOf(FinoteTheme.sizes.accountTile * fontScale, maxWidth)
            LazyRow(
                modifier = Modifier.escapeSidePadding(side),
                contentPadding = PaddingValues(horizontal = side),
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
            ) {
                items(tiles, key = { it.key }) { tile ->
                    AccountTileCard(
                        tile = tile,
                        onClick = { onIntent(tile.intent) },
                        hasDetailLine = hasDetailLine,
                        modifier = Modifier.width(width),
                    )
                }
            }
        }
    }
}

private val AccountTile.hasDetail: Boolean
    get() =
        when (this) {
            is AccountTile.Single -> dueDate != null
            is AccountTile.Bank -> true
        }

private val AccountTile.key: String
    get() =
        when (this) {
            is AccountTile.Single -> account.id
            is AccountTile.Bank -> GROUP_KEY_PREFIX + packageName
        }

private val AccountTile.intent: OverviewIntent
    get() =
        when (this) {
            is AccountTile.Single -> OverviewIntent.AccountClicked(account.id)
            is AccountTile.Bank -> OverviewIntent.AccountsClicked
        }
