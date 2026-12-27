package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicLayout
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicRow
import nl.giejay.android.tv.immich.ui.components.mosaic.focusMosaicCell
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val SQUARES_PER_ROW = 6

/** How many lines before the end the next page is requested. */
private const val PREFETCH_LINES = 4

/** Lines above the photos: the header that scrolls along. */
private const val HEADER_LINES = 1

/**
 * Reusable day-grouped photo grid with a full-width header, near-end pagination, and focus
 * restoration for a specific asset (e.g. when returning from the photo slider).
 *
 * @param firstItemRequester gets the focus when Back scrolls the grid to the top
 */
@Composable
fun AssetGridContent(
    dayGroups: List<AssetDayGroup>,
    photoLayout: PhotoLayout,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onClickAsset: (String) -> Unit,
    firstItemRequester: FocusRequester,
    modifier: Modifier = Modifier,
    focusedAssetId: String? = null,
    onFocusedAssetConsumed: () -> Unit = {},
    squaresPerRow: Int = SQUARES_PER_ROW,
    headerContent: @Composable () -> Unit,
) {
    val listState = rememberLazyListState()
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val gap = ImmichTheme.spacing.xs

    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth
        val density = LocalDensity.current
        val grid = remember(dayGroups, photoLayout, squaresPerRow, widthPx, density, gap) {
            with(density) {
                layOutAssetGrid(
                    dayGroups = dayGroups,
                    photoLayout = photoLayout,
                    squaresPerRow = squaresPerRow,
                    contentWidthPx = widthPx,
                    rowHeightPx = MosaicLayout.ROW_HEIGHT.roundToPx(),
                    gapPx = gap.roundToPx(),
                )
            }
        }
        ScrollToTopBackHandler(listState = listState, hasItems = true, firstItemRequester = firstItemRequester)
        AssetGridPrefetch(listState, hasMore, isLoadingMore, onLoadMore)
        AssetGridFocusRestoration(listState, focusedAssetId, grid, requesters, onFocusedAssetConsumed)
        AssetGridBody(grid, listState, requesters, onClickAsset, headerContent)
    }
}

/** The header, then a line for every day heading and every row of photos. */
@Composable
private fun AssetGridBody(
    grid: AssetGridLayout,
    listState: LazyListState,
    requesters: MutableMap<String, FocusRequester>,
    onClickAsset: (String) -> Unit,
    headerContent: @Composable () -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val scope = rememberCoroutineScope()
    val moveFocus: (String, Int) -> Boolean = { fromId, keyCode ->
        val targetId = grid.neighbors[fromId]?.towards(keyCode)
        if (targetId != null) {
            scope.launch {
                focusMosaicCell(targetId, grid.lineOf(targetId) + HEADER_LINES, listState, requesters)
            }
        }
        // At the edges the default focus search goes on to the header or the navigation rail.
        targetId != null
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("asset_grid"),
        contentPadding = PaddingValues(vertical = spacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        item(key = "grid_header") { headerContent() }
        items(grid.lines, key = { it.key }) { line ->
            when (line) {
                is AssetGridLine.DayHeader -> DayGroupHeader(line.group)
                is AssetGridLine.Photos -> MosaicRow(
                    cells = line.cells,
                    gap = spacing.xs,
                    requesters = requesters,
                    onDpad = { cell, keyCode -> moveFocus(cell.id, keyCode) },
                ) { cell, tileModifier ->
                    AssetThumbnailTile(
                        item = cell.item,
                        onClick = { onClickAsset(cell.id) },
                        modifier = tileModifier.testTag("asset_tile_${cell.id}"),
                    )
                }
            }
        }
    }
}

/** Requests the next page shortly before the user reaches the end, so paging stays invisible. */
@Composable
private fun AssetGridPrefetch(
    listState: LazyListState,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(listState, hasMore, isLoadingMore) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= info.totalItemsCount - PREFETCH_LINES && info.totalItemsCount > 0
        }
            .distinctUntilChanged()
            .filter { it && hasMore && !isLoadingMore }
            .collect { onLoadMore() }
    }
}

/** Gives the focus back to an asset when returning from another screen, e.g. the photo slider. */
@Composable
private fun AssetGridFocusRestoration(
    listState: LazyListState,
    focusedAssetId: String?,
    grid: AssetGridLayout,
    requesters: Map<String, FocusRequester>,
    onFocusedAssetConsumed: () -> Unit,
) {
    LaunchedEffect(focusedAssetId, grid) {
        val targetId = focusedAssetId ?: return@LaunchedEffect
        val line = grid.lineOf(targetId)
        if (line >= 0) {
            focusMosaicCell(targetId, line + HEADER_LINES, listState, requesters)
            onFocusedAssetConsumed()
        }
    }
}

@Composable
private fun DayGroupHeader(group: AssetDayGroup) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    val countLabel = group.itemCount?.let { stringResource(R.string.album_item_count, it) }
        ?: stringResource(R.string.album_item_count_at_least, group.items.size)
    val meta = listOfNotNull(group.placeLabel, countLabel).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.md, bottom = spacing.xxs)
            .testTag("asset_day_header"),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = group.dateLabel,
            style = ImmichTheme.typography.title,
            color = colors.onBackground,
        )
        Text(
            text = meta,
            style = ImmichTheme.typography.caption,
            color = colors.muted,
        )
    }
}
