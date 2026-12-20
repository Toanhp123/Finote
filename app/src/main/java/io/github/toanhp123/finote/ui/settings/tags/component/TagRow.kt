package io.github.toanhp123.finote.ui.settings.tags.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon

/** A tag in its color. A tap on the row edits it; the trailing button opens its actions. */
@Composable
fun TagRow(
    tag: Tag,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FinoteListRow(
        title = tag.name,
        modifier = modifier,
        leading = { CategoryIcon(R.drawable.ic_label, tag.color, contentDescription = null) },
        trailing = {
            FinoteIconButton(
                iconRes = R.drawable.ic_more_horiz,
                contentDescription = stringResource(R.string.tag_more_cd, tag.name),
                onClick = onMore,
            )
        },
        onClick = onClick,
        isTrailingTouchTarget = true,
    )
}
