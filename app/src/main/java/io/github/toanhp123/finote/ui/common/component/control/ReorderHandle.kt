package io.github.toanhp123.finote.ui.common.component.control

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The drag handle of a reorderable row, named after the row's [title]. It also gives a screen reader "Move up" and
 * "Move down" actions; a null [onMoveUp] or [onMoveDown] (first or last row) leaves that action out. The actions merge
 * into the row when the row merges its descendants.
 */
@Composable
fun ReorderableCollectionItemScope.ReorderHandle(
    title: String,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val moveUp = stringResource(R.string.reorder_move_up)
    val moveDown = stringResource(R.string.reorder_move_down)
    Box(
        modifier =
            modifier
                .size(FinoteTheme.sizes.touchTarget)
                .draggableHandle()
                .semantics {
                    customActions =
                        listOfNotNull(
                            onMoveUp?.let { moveAction(moveUp, it) },
                            onMoveDown?.let { moveAction(moveDown, it) },
                        )
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_drag_handle),
            contentDescription = stringResource(R.string.reorder_drag_handle, title),
            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
            tint = FinoteTheme.scheme.onSurfaceVariant,
        )
    }
}

private fun moveAction(
    label: String,
    move: () -> Unit,
) = CustomAccessibilityAction(label) {
    move()
    true
}

@FinotePreviews
@Composable
private fun ReorderHandlePreview() {
    FinotePreviewSurface {
        val listState = rememberLazyListState()
        val reorderState = rememberReorderableLazyListState(listState) { _, _ -> }
        LazyColumn(state = listState) {
            item(key = "row") {
                ReorderableItem(reorderState, key = "row") {
                    ReorderHandle(title = "Food", onMoveUp = null, onMoveDown = {})
                }
            }
        }
    }
}
