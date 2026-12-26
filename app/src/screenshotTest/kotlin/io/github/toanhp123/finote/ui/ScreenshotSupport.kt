package io.github.toanhp123.finote.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden

internal const val PHONE = "spec:width=360dp,height=640dp"

/** The usual trio for a screen: light, dark, and font scale 2. */
@Preview(name = "Light", device = PHONE)
@Preview(name = "Dark", device = PHONE, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", device = PHONE, fontScale = 2f)
internal annotation class ScreenPreviews

/** Light and font scale 2: the two looks that decide whether a sheet or a row of chips fits. */
@Preview(name = "Light", device = PHONE)
@Preview(name = "Large font", device = PHONE, fontScale = 2f)
internal annotation class LightAndLarge

/** The trio on a tall phone, so one image shows a long form and the actions under it. */
@Preview(name = "Light", device = "spec:width=360dp,height=1500dp")
@Preview(name = "Dark", device = "spec:width=360dp,height=1500dp", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", device = "spec:width=360dp,height=1500dp", fontScale = 2f)
internal annotation class TallScreenPreviews

/** Light and dark on a tall phone: the two looks of a screen with amounts hidden. */
@Preview(name = "Light", device = "spec:width=360dp,height=1500dp")
@Preview(name = "Dark", device = "spec:width=360dp,height=1500dp", uiMode = Configuration.UI_MODE_NIGHT_YES)
internal annotation class TallLightAndDark

/** Draws [content] as the app does while the Overview eye hides amounts. */
@Composable
internal fun AmountsHidden(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalAmountsHidden provides true, content = content)
