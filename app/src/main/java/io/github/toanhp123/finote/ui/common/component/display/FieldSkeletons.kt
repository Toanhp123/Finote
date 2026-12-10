package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val PREVIEW_FIELDS = 3

/**
 * The loading state of a form: [count] [FinoteSkeleton] blocks, one per field, `lg` apart like the fields of a group.
 * The caller draws the side margin (a `FinoteForm` already does) and keeps its own footer out while loading.
 */
@Composable
fun FieldSkeletons(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
        repeat(count) { FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget)) }
    }
}

@FinotePreviews
@Composable
private fun FieldSkeletonsPreview() {
    FinotePreviewSurface { FieldSkeletons(count = PREVIEW_FIELDS) }
}
