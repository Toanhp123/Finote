package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import io.github.toanhp123.finote.ui.common.theme.color.categoryIconColors
import java.util.Locale

/** First letter or digit of [name], uppercased; null when the name starts with anything else. */
internal fun monogramOf(name: String): String? =
    name
        .trim()
        .firstOrNull()
        ?.takeIf { it.isLetterOrDigit() }
        ?.toString()
        ?.uppercase(Locale.ROOT)

/** A palette color picked by the name, so one merchant keeps its color. Not a security use of `hashCode`. */
internal fun monogramColorArgb(name: String): Int =
    CategoryPaletteArgb[
        name
            .trim()
            .lowercase()
            .hashCode()
            .mod(CategoryPaletteArgb.size),
    ]

/** A round tile with the merchant's initial, or a store icon when there is none. The row title names the merchant. */
@Composable
fun MerchantMonogram(
    name: String,
    modifier: Modifier = Modifier,
) {
    val tile = categoryIconColors(monogramColorArgb(name), FinoteTheme.isDark)
    val monogram = monogramOf(name)
    Box(
        modifier = modifier.size(FinoteTheme.sizes.avatar).clip(FinoteTheme.shapes.full).background(tile.container),
        contentAlignment = Alignment.Center,
    ) {
        if (monogram != null) {
            Text(
                text = monogram,
                color = tile.icon,
                style = FinoteTheme.typography.rowTitle.copy(fontWeight = FontWeight.SemiBold),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_storefront),
                contentDescription = null,
                modifier = Modifier.size(FinoteTheme.sizes.iconSm),
                tint = tile.icon,
            )
        }
    }
}

@FinotePreviews
@Composable
private fun MerchantMonogramPreview() {
    FinotePreviewSurface {
        Row {
            MerchantMonogram(name = "Highlands")
            MerchantMonogram(name = "7-Eleven")
            MerchantMonogram(name = "@home")
        }
    }
}
