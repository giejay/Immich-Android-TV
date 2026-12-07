package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val ASSET_GRID_COLUMNS = 6
private const val PREFETCH_THRESHOLD = 12

/**
 * Reusable day-grouped square asset grid with optional full-width header, near-end pagination,
 * and focus restoration for a specific asset (e.g. when returning from the photo slider).
 */
@Composable
fun AssetGridContent(
    dayGroups: List<AssetDayGroup>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onClickAsset: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusedAssetId: String? = null,
    onFocusedAssetConsumed: () -> Unit = {},
    columns: Int = ASSET_GRID_COLUMNS,
    firstItemRequester: FocusRequester? = null,
    headerContent: (@Composable () -> Unit)? = null,
) {
    val spacing = ImmichTheme.spacing
    val gridState = rememberLazyGridState()
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    var isFirstItemFocused by remember { mutableStateOf(false) }

    val effectiveFirstRequester = firstItemRequester
        ?: requesters[dayGroups.firstOrNull()?.items?.firstOrNull()?.id]

    ScrollToTopBackHandler(
        gridState = gridState,
        hasItems = dayGroups.isNotEmpty() || headerContent != null,
        isFirstItemFocused = isFirstItemFocused,
        firstItemRequester = effectiveFirstRequester,
    )

    AssetGridPrefetch(gridState, hasMore, isLoadingMore, onLoadMore)
    AssetGridFocusRestoration(
        gridState = gridState,
        focusedAssetId = focusedAssetId,
        dayGroups = dayGroups,
        hasHeader = headerContent != null,
        requesters = requesters,
        onFocusedAssetConsumed = onFocusedAssetConsumed,
    )

    AssetGridBody(
        columns = columns,
        gridState = gridState,
        spacing = spacing,
        modifier = modifier,
        headerContent = headerContent,
        dayGroups = dayGroups,
        requesters = requesters,
        onClickAsset = onClickAsset,
        onFirstItemFocused = { isFirstItemFocused = it },
    )
}

/**
 * Renders the 2D grid layout:
 * 1. An optional full-width header slot (e.g. hero banner / action bar).
 * 2. Section date headers for each day group.
 * 3. Individual square asset thumbnail tiles wired to focus requesters.
 */
@Composable
private fun AssetGridBody(
    columns: Int,
    gridState: LazyGridState,
    spacing: nl.giejay.android.tv.immich.ui.theme.ThemeSpacing,
    modifier: Modifier,
    headerContent: (@Composable () -> Unit)?,
    dayGroups: List<AssetDayGroup>,
    requesters: MutableMap<String, FocusRequester>,
    onClickAsset: (String) -> Unit,
    onFirstItemFocused: (Boolean) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = modifier.testTag("asset_grid"),
        contentPadding = PaddingValues(
            top = spacing.screenVertical,
            bottom = spacing.screenVertical,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (headerContent != null) {
            item(key = "grid_header", span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.onFirstItemFocusChanged(onFirstItemFocused)) {
                    headerContent()
                }
            }
        }
        dayGroups.forEach { group ->
            if (group.dateLabel.isNotBlank()) {
                item(key = "day_header_${group.key}", span = { GridItemSpan(maxLineSpan) }) {
                    DayGroupHeader(group = group)
                }
            }
            items(group.items, key = { it.id }) { item ->
                val requester = requesters.getOrPut(item.id) { FocusRequester() }
                val isFirstTile = headerContent == null &&
                    item.id == dayGroups.firstOrNull()?.items?.firstOrNull()?.id
                val firstModifier = if (isFirstTile) {
                    Modifier.onFirstItemFocusChanged(onFirstItemFocused)
                } else {
                    Modifier
                }
                AssetThumbnailTile(
                    item = item,
                    onClick = { onClickAsset(item.id) },
                    modifier = Modifier
                        .focusRequester(requester)
                        .then(firstModifier)
                        .testTag("asset_tile_${item.id}"),
                )
            }
        }
    }
}

/**
 * Monitors the grid's visible scroll bounds via [snapshotFlow].
 * When the last visible item reaches within [PREFETCH_THRESHOLD] of the total item count,
 * it invokes [onLoadMore] to silently prefetch the next page of assets before the user hits the bottom.
 */
@Composable
private fun AssetGridPrefetch(
    gridState: LazyGridState,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(gridState, hasMore, isLoadingMore) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= info.totalItemsCount - PREFETCH_THRESHOLD && info.totalItemsCount > 0
        }
            .distinctUntilChanged()
            .filter { it && hasMore && !isLoadingMore }
            .collect { onLoadMore() }
    }
}

/**
 * Restores D-pad focus onto a specific asset tile when returning from another screen (e.g. photo slider):
 * 1. Calculates the asset's flat grid index across day headers and grid items.
 * 2. Scrolls [gridState] to that item so its Composable node is composed in the viewport.
 * 3. Requests focus on its [FocusRequester] and acknowledges via [onFocusedAssetConsumed].
 */
@Composable
private fun AssetGridFocusRestoration(
    gridState: LazyGridState,
    focusedAssetId: String?,
    dayGroups: List<AssetDayGroup>,
    hasHeader: Boolean,
    requesters: Map<String, FocusRequester>,
    onFocusedAssetConsumed: () -> Unit,
) {
    LaunchedEffect(focusedAssetId, dayGroups) {
        val targetId = focusedAssetId ?: return@LaunchedEffect
        val flatIndex = findFlatIndex(dayGroups, targetId, hasHeader = hasHeader)
        if (flatIndex >= 0) {
            gridState.scrollToItem(flatIndex)
            withFrameNanos { }
            runCatching { requesters[targetId]?.requestFocus() }
            onFocusedAssetConsumed()
        }
    }
}

@Composable
private fun DayGroupHeader(group: AssetDayGroup) {
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    val countLabel = stringResource(R.string.album_item_count, group.items.size)
    val meta = listOfNotNull(group.placeLabel, countLabel).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.md, bottom = spacing.xxs),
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

private fun findFlatIndex(
    dayGroups: List<AssetDayGroup>,
    targetId: String,
    hasHeader: Boolean,
): Int {
    var index = if (hasHeader) 1 else 0
    for (group in dayGroups) {
        if (group.dateLabel.isNotBlank()) index += 1
        val itemOffset = group.items.indexOfFirst { it.id == targetId }
        if (itemOffset >= 0) return index + itemOffset
        index += group.items.size
    }
    return -1
}
