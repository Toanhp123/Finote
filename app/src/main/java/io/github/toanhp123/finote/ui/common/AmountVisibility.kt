package io.github.toanhp123.finote.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/** True while the user hides amounts. `MainActivity` provides it; anywhere else amounts show. */
val LocalAmountsHidden = staticCompositionLocalOf { false }

/** For what the user types or confirms: amounts in [content] always show. */
@Composable
fun AmountsAlwaysShown(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAmountsHidden provides false, content = content)
}

/**
 * Replaces the spoken text of a sentence that holds an amount, only while amounts are hidden. Semantics `text`, never a
 * content description: a description would silence the rest of a merged row.
 */
@Composable
fun Modifier.spokenWhenHidden(spoken: String): Modifier =
    if (LocalAmountsHidden.current) clearAndSetSemantics { text = AnnotatedString(spoken) } else this
