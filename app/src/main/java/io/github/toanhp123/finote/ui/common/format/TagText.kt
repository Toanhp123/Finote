package io.github.toanhp123.finote.ui.common.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.error.TagError

/**
 * The line under the tag name field, or null when there is nothing to say. A storage failure and a missing tag
 * share the generic text: neither is the user's to fix.
 */
@Composable
fun tagErrorText(
    error: TagError?,
    hasSaveFailed: Boolean,
): String? =
    when (error) {
        TagError.NameBlank -> stringResource(R.string.tag_error_name_blank)
        TagError.NameTooLong -> stringResource(R.string.tag_error_name_too_long)
        TagError.NameTaken -> stringResource(R.string.tag_error_name_taken)
        TagError.NotFound -> stringResource(R.string.tag_error_save)
        null -> if (hasSaveFailed) stringResource(R.string.tag_error_save) else null
    }
