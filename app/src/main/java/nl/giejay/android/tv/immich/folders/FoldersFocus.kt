package nl.giejay.android.tv.immich.folders

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed

/** The first subfolder row of this folder, or the "Up to …" row when there is nothing below it. */
internal fun FolderNode?.firstRow(): FolderFocusTarget =
    this?.children?.firstOrNull()?.let { FolderFocusTarget.Row(it.fullPath) } ?: FolderFocusTarget.Up

/** The row of the folder in the preview; `null` at the root while no folder is previewed. */
internal fun FoldersUiState.previewedRow(
    rowRequesters: Map<String, FocusRequester>,
    upRequester: FocusRequester,
): FocusRequester? = when {
    focusedFolderPath != null -> rowRequesters[focusedFolderPath]
    breadcrumbs.isNotEmpty() -> upRequester
    else -> null
}

/** Applies a [FolderFocusRequest] for a row of the list; [PreviewTileFocusEffect] handles the tiles. */
@Composable
internal fun FolderRowFocusEffect(
    state: FoldersUiState,
    listState: LazyListState,
    rowRequesters: Map<String, FocusRequester>,
    upRequester: FocusRequester,
    onApplied: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.focusRequest) {
        val target = state.focusRequest?.target
        if (target == null || target is FolderFocusTarget.Asset) return@LaunchedEffect
        // While the slider is still closing it holds focus, and the request would be lost.
        lifecycle.withResumed { }
        // The new level has to be composed before the row has a requester.
        withFrameNanos { }
        focusRow(target, state, listState, rowRequesters, upRequester)
        onApplied()
    }
}

private suspend fun focusRow(
    target: FolderFocusTarget,
    state: FoldersUiState,
    listState: LazyListState,
    rowRequesters: Map<String, FocusRequester>,
    upRequester: FocusRequester,
) {
    val hasUpRow = state.breadcrumbs.isNotEmpty()
    when (target) {
        is FolderFocusTarget.Row -> {
            val index = state.subfolders.indexOfFirst { it.fullPath == target.fullPath }
            if (index >= 0) {
                listState.scrollToItem(if (hasUpRow) index + 1 else index)
                withFrameNanos { }
                rowRequesters[target.fullPath]?.let { runCatching { it.requestFocus() } }
            }
        }
        FolderFocusTarget.Up -> if (hasUpRow) {
            listState.scrollToItem(0)
            withFrameNanos { }
            runCatching { upRequester.requestFocus() }
        }
        is FolderFocusTarget.Asset -> Unit
    }
}

/** Returns focus to the tile of [assetToFocus], which holds [tileRequester], and scrolls to it if needed. */
@Composable
internal fun PreviewTileFocusEffect(
    assetToFocus: String?,
    assets: List<FolderPreviewAsset>,
    gridState: LazyGridState,
    tileRequester: FocusRequester,
    onApplied: () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(assetToFocus) {
        if (assetToFocus == null) return@LaunchedEffect
        lifecycle.withResumed { }
        withFrameNanos { }
        val index = assets.indexOfFirst { it.id == assetToFocus }
        if (index >= 0) {
            // Scrolling to a tile that is already visible would needlessly move the grid.
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                gridState.scrollToItem(index)
                withFrameNanos { }
            }
            runCatching { tileRequester.requestFocus() }
        }
        onApplied()
    }
}
