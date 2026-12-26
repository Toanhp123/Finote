package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.spokenWhenHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

/**
 * Every amount on screen goes through here. It never wraps and never breaks a number.
 * Income and transfer have a fixed color. Expense and neutral use the color of [style], or `onSurface` when it has
 * none: ordinary spending is not a problem, so it is not red.
 * In large amounts (from `amountMedium` up) the dong sign is smaller and in the secondary color.
 * With [shrinkToFit] the text gets smaller, down to half of [style], when the width is not enough.
 * Past that floor it clips. A [style] without a font size in sp gets no small sign and no shrinking.
 * While [LocalAmountsHidden] is true every amount draws the same mask in the secondary color, whatever its kind or
 * [style], and a screen reader hears that it is hidden.
 */
@Composable
fun MoneyText(
    amount: Long,
    kind: MoneyKind,
    modifier: Modifier = Modifier,
    style: TextStyle = FinoteTheme.typography.amountSmall,
    shrinkToFit: Boolean = false,
) {
    val text = moneyString(amount, kind)
    val colors = FinoteTheme.colors
    val color =
        when {
            LocalAmountsHidden.current -> FinoteTheme.scheme.onSurfaceVariant
            kind == MoneyKind.Income -> colors.income.color
            kind == MoneyKind.Transfer -> colors.transfer.color
            else -> style.color.takeOrElse { FinoteTheme.scheme.onSurface }
        }
    val typography = FinoteTheme.typography
    val signStyle =
        if (style.fontSize.isSp && style.fontSize >= typography.amountMedium.fontSize) {
            typography.currencySign.copy(color = FinoteTheme.scheme.onSurfaceVariant)
        } else {
            null
        }
    Text(
        text = remember(text, signStyle) { moneyAnnotated(text, signStyle) },
        modifier = modifier.spokenWhenHidden(spokenMoneyString(amount, kind)),
        color = color,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize =
            if (shrinkToFit && style.fontSize.isSp) {
                TextAutoSize.StepBased(minFontSize = style.fontSize / 2, maxFontSize = style.fontSize)
            } else {
                null
            },
    )
}

/**
 * The text of [MoneyText] as a plain string, for an amount inside a translated sentence
 * (word order differs per locale). Only this file calls `formatMoney`, so every amount is masked here while
 * [LocalAmountsHidden] is true: `MoneyText` for a view, this for a sentence.
 */
@Composable
fun moneyString(
    amount: Long,
    kind: MoneyKind,
): String {
    if (LocalAmountsHidden.current) return stringResource(R.string.amount_mask)
    val locale = LocalConfiguration.current.locales[0]
    return remember(amount, kind, locale) { formatMoney(amount, kind, locale) }
}

/** [moneyString] for a screen reader: while hidden it says so, where the mask would be read as punctuation. */
@Composable
fun spokenMoneyString(
    amount: Long,
    kind: MoneyKind,
): String = if (LocalAmountsHidden.current) stringResource(R.string.amount_hidden_cd) else moneyString(amount, kind)

/** Puts [signStyle] on each dong sign (U+20AB) of [text]. A null style leaves the text plain. */
internal fun moneyAnnotated(
    text: String,
    signStyle: SpanStyle?,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        if (signStyle != null) {
            text.forEachIndexed { i, c -> if (c == '\u20AB') addStyle(signStyle, i, i + 1) }
        }
    }

@FinotePreviews
@Composable
private fun MoneyTextPreview() {
    FinotePreviewSurface {
        Column {
            MoneyText(amount = 45_000, kind = MoneyKind.Expense)
            MoneyText(amount = 15_000_000, kind = MoneyKind.Income)
            MoneyText(amount = 2_000_000, kind = MoneyKind.Transfer)
            MoneyText(amount = 12_450_000, kind = MoneyKind.Neutral)
        }
    }
}
