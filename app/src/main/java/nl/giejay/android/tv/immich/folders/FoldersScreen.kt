package nl.giejay.android.tv.immich.folders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.ui.components.AssetThumbnailTile
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvEmptyState
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val PREVIEW_COLUMNS = 5

/**
 * Two-pane folder browser: subfolders on the left, the assets of the focused folder on the right.
 * Back steps up one level (restoring focus to the row it came from) before the shell leaves to the
 * nav rail; see `docs/architecture/roadmap.md`, slice 4.5.
 */
@Composable
fun FoldersScreen(
    state: FoldersUiState,
    onAction: (FoldersAction) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    onPlayFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val listState = rememberLazyListState()
    val rowRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val upRequester = remember { FocusRequester() }
    val playRequester = remember { FocusRequester() }
    val firstRow = state.subfolders.firstOrNull()?.fullPath

    BackHandler(enabled = state.breadcrumbs.isNotEmpty()) { onAction(FoldersAction.StepUp) }

    LaunchedEffect(state.focusRequest) {
        val request = state.focusRequest ?: return@LaunchedEffect
        applyFocusRequest(request, state, listState, rowRequesters, upRequester)
        onAction(FoldersAction.ConsumeFocusRequest)
    }

    Column(
        modifier = modifier
            .testTag("folders_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical)
            .focusEntryTarget {
                firstRow?.let { rowRequesters[it] }
                    ?: if (state.breadcrumbs.isNotEmpty()) upRequester else playRequester
            },
    ) {
        FoldersHeader(
            state = state,
            playRequester = playRequester,
            onAction = onAction,
            onPlayFolder = onPlayFolder,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        when {
            state.isLoadingTree -> TvLoadingState()
            state.errorMessage != null -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.folders_error_title) },
                onRetry = { onAction(FoldersAction.Refresh) },
            )
            else -> Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                FoldersListPane(
                    state = state,
                    listState = listState,
                    rowRequesters = rowRequesters,
                    upRequester = upRequester,
                    onAction = onAction,
                )
                FolderPreviewPane(
                    state = state,
                    onOpenAsset = onOpenAsset,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun FoldersHeader(
    state: FoldersUiState,
    playRequester: FocusRequester,
    onAction: (FoldersAction) -> Unit,
    onPlayFolder: () -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.folders),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        if (state.breadcrumbs.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
        } else {
            LazyRow(
                modifier = Modifier.weight(1f).testTag("folder_breadcrumbs"),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                items(state.breadcrumbs, key = { it.path }) { crumb ->
                    TvChip(
                        label = crumb.name,
                        selected = crumb.path == state.currentPath,
                        onClick = { onAction(FoldersAction.NavigateTo(crumb.path)) },
                        modifier = Modifier.testTag("folder_crumb_${crumb.path}"),
                    )
                }
            }
        }
        IncludeSubfoldersChip(
            checked = state.includeSubfolders,
            onToggle = { onAction(FoldersAction.ToggleIncludeSubfolders) },
        )
        TvPillButton(
            label = stringResource(R.string.folders_play),
            emphasized = true,
            enabled = state.canPlay,
            onClick = onPlayFolder,
            modifier = Modifier
                .focusRequester(playRequester)
                .testTag("folders_play"),
        )
    }
}

@Composable
private fun IncludeSubfoldersChip(checked: Boolean, onToggle: () -> Unit) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .tvSelectable(shape = ImmichTheme.shapes.pill, selected = checked, onClick = onToggle)
            .background(if (checked) colors.surfaceVariant else colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs)
            .testTag("folders_include_subfolders"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.folders_include_subfolders),
            style = ImmichTheme.typography.label,
            color = colors.onSurface,
        )
        BentoSwitch(checked = checked)
    }
}

@Composable
private fun FolderPreviewPane(
    state: FoldersUiState,
    onOpenAsset: (assetId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    val hasAssets = state.previewAssets.isNotEmpty()
    Column(modifier = modifier.testTag("folder_preview")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = if (state.previewFolderName.isBlank()) {
                    stringResource(R.string.folders_preview_none)
                } else {
                    stringResource(R.string.folders_preview, state.previewFolderName)
                },
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (hasAssets) {
                Text(
                    text = stringResource(R.string.album_item_count, state.previewAssets.size),
                    style = ImmichTheme.typography.caption,
                    color = colors.muted,
                )
            }
        }
        if (hasAssets) {
            Text(
                text = stringResource(R.string.folders_preview_hint),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
        }
        Spacer(modifier = Modifier.height(spacing.sm))
        when {
            state.isLoadingPreview && !hasAssets -> TvLoadingState()
            state.previewErrorMessage != null -> TvEmptyState(message = state.previewErrorMessage)
            !hasAssets -> TvEmptyState(
                message = if (state.currentPath.isEmpty() && state.focusedFolderPath == null) {
                    stringResource(R.string.folders_preview_select)
                } else {
                    stringResource(R.string.folders_preview_empty)
                },
            )
            else -> PreviewGrid(
                assets = state.previewAssets,
                onOpenAsset = onOpenAsset,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PreviewGrid(
    assets: List<FolderPreviewAsset>,
    onOpenAsset: (assetId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Fixed(PREVIEW_COLUMNS),
        modifier = modifier.testTag("folder_preview_grid"),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        gridItems(assets, key = { it.id }) { asset ->
            AssetThumbnailTile(
                item = asset.toGridItem(),
                onClick = { onOpenAsset(asset.id) },
                modifier = Modifier.testTag("folder_preview_tile_${asset.id}"),
            )
        }
    }
}

private fun FolderPreviewAsset.toGridItem() = AssetGridItem(
    id = id,
    thumbnailUrl = thumbnailUrl,
    isVideo = isVideo,
    contentDescription = contentDescription,
)

/** Runs after the new level has been composed, so the row the request names has a requester. */
private suspend fun applyFocusRequest(
    request: FolderFocusRequest,
    state: FoldersUiState,
    listState: LazyListState,
    rowRequesters: Map<String, FocusRequester>,
    upRequester: FocusRequester,
) {
    withFrameNanos { }
    when (val target = request.target) {
        is FolderFocusTarget.Row -> {
            val index = state.subfolders.indexOfFirst { it.fullPath == target.fullPath }
            if (index >= 0) {
                listState.scrollToItem(if (state.breadcrumbs.isEmpty()) index else index + 1)
                withFrameNanos { }
                rowRequesters[target.fullPath]?.let { runCatching { it.requestFocus() } }
            }
        }
        FolderFocusTarget.Up -> if (state.breadcrumbs.isNotEmpty()) {
            listState.scrollToItem(0)
            withFrameNanos { }
            runCatching { upRequester.requestFocus() }
        }
    }
}
