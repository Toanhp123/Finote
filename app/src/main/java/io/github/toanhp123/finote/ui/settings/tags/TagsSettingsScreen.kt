package io.github.toanhp123.finote.ui.settings.tags

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.tags.component.TagActionsSheet
import io.github.toanhp123.finote.ui.settings.tags.component.TagDeleteDialog
import io.github.toanhp123.finote.ui.settings.tags.component.TagFormDialog
import io.github.toanhp123.finote.ui.settings.tags.component.TagRow
import kotlinx.coroutines.launch

@Composable
fun TagsSettingsRoute(
    viewModel: TagsSettingsViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: () -> Unit,
    onOpenSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.category_snack_failed)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            TagsSettingsEffect.ActionFailed -> scope.launch { snackbarState.show(failed) }
            is TagsSettingsEffect.OpenSearch -> onOpenSearch(effect.tagId)
        }
    }
    TagsSettingsScreen(state, viewModel::onIntent, onClose, modifier, contentPadding)
}

@Composable
fun TagsSettingsScreen(
    state: TagsSettingsState,
    onIntent: (TagsSettingsIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // Which row's actions sheet is open: a UI-only choice that needs no ViewModel round trip.
    var actionsId by rememberSaveable { mutableStateOf<String?>(null) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinoteTopBar(
                title = stringResource(R.string.tag_label),
                onBack = onBack,
                actions = {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = stringResource(R.string.tag_add),
                        onClick = { onIntent(TagsSettingsIntent.AddClicked) },
                    )
                },
            )
            TagList(state, onIntent, contentPadding, onMore = { actionsId = it })
        }
        TagActionsSheet(
            tag = state.tags.firstOrNull { it.id == actionsId },
            onIntent = onIntent,
            onDismiss = { actionsId = null },
        )
        TagFormDialog(dialog = state.dialog as? TagsDialog.Edit, onIntent = onIntent)
        TagDeleteDialog(isVisible = state.dialog is TagsDialog.Delete, onIntent = onIntent)
    }
}

@Composable
private fun TagList(
    state: TagsSettingsState,
    onIntent: (TagsSettingsIntent) -> Unit,
    contentPadding: PaddingValues,
    onMore: (String) -> Unit,
) {
    val spacing = FinoteTheme.spacing
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = spacing.lg,
                    end = spacing.lg,
                    bottom = spacing.lg + contentPadding.calculateBottomPadding(),
                ),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        if (state.tags.isEmpty()) {
            // A failed first read must not look like "no tags": the user would add duplicates.
            if (state.isLoadFailed) {
                FinoteEmptyState(iconRes = R.drawable.ic_label, title = stringResource(R.string.tag_load_failed))
            } else {
                FinoteEmptyState(
                    iconRes = R.drawable.ic_label,
                    title = stringResource(R.string.tag_empty),
                    action = {
                        FinoteButton(
                            text = stringResource(R.string.tag_add),
                            onClick = { onIntent(TagsSettingsIntent.AddClicked) },
                            leadingIcon = R.drawable.ic_add,
                        )
                    },
                )
            }
        } else {
            if (state.live.isNotEmpty()) {
                FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = spacing.none) {
                    TagRows(state.live, onIntent, onMore)
                }
            }
            if (state.archived.isNotEmpty()) {
                FinoteSection(title = stringResource(R.string.tag_archived_section)) {
                    TagRows(state.archived, onIntent, onMore)
                }
            }
        }
    }
}

@Composable
private fun TagRows(
    tags: List<Tag>,
    onIntent: (TagsSettingsIntent) -> Unit,
    onMore: (String) -> Unit,
) {
    FinoteRowList(tags) { tag ->
        TagRow(
            tag = tag,
            onClick = { onIntent(TagsSettingsIntent.TagClicked(tag.id)) },
            onMore = { onMore(tag.id) },
        )
    }
}

@FinotePreviews
@Composable
private fun TagsSettingsScreenPreview() {
    FinotePreviewSurface {
        TagsSettingsScreen(
            state =
                TagsSettingsState(
                    tags =
                        listOf(
                            Tag(
                                "1",
                                "Tết",
                                PreviewRedArgb,
                                isArchived = false,
                                createdAt = 0L,
                                updatedAt = 0L,
                                deletedAt = null,
                            ),
                            Tag(
                                "2",
                                "Du lịch 2024",
                                PreviewRedArgb,
                                isArchived = true,
                                createdAt = 0L,
                                updatedAt = 0L,
                                deletedAt = null,
                            ),
                        ),
                ),
            onIntent = {},
            onBack = {},
        )
    }
}
