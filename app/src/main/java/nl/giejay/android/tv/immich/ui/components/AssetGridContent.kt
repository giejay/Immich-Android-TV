package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.album.details.AssetGridItem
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
    headerContent: (@Composable () -> Unit)? = null,
) {
    val spacing = ImmichTheme.spacing
    val gridState = rememberLazyGridState()
    val requesters = remember { mutableMapOf<String, FocusRequester>() }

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

    LaunchedEffect(focusedAssetId, dayGroups) {
        val targetId = focusedAssetId ?: return@LaunchedEffect
        val flatIndex = findFlatIndex(dayGroups, targetId, hasHeader = headerContent != null)
        if (flatIndex >= 0) {
            gridState.scrollToItem(flatIndex)
            withFrameNanos { }
            runCatching { requesters[targetId]?.requestFocus() }
            onFocusedAssetConsumed()
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(ASSET_GRID_COLUMNS),
        state = gridState,
        modifier = modifier.testTag("asset_grid"),
        contentPadding = PaddingValues(bottom = spacing.screenVertical),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (headerContent != null) {
            item(key = "grid_header", span = { GridItemSpan(maxLineSpan) }) {
                headerContent()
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
                AssetSquareTile(
                    item = item,
                    onClick = { onClickAsset(item.id) },
                    modifier = Modifier
                        .focusRequester(requester)
                        .testTag("asset_tile_${item.id}"),
                )
            }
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

@Composable
private fun AssetSquareTile(
    item: AssetGridItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .tvSelectable(shape = ImmichTheme.shapes.chip, onClick = onClick)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = item.thumbnailUrl,
            contentDescription = item.contentDescription,
            fallbackLabel = item.contentDescription,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo) {
            Text(
                text = "VIDEO",
                style = ImmichTheme.typography.caption,
                color = colors.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(spacing.xxs)
                    .clip(ImmichTheme.shapes.pill)
                    .background(colors.scrim)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
            )
        }
        if (item.isFavorite) {
            Text(
                text = "★",
                style = ImmichTheme.typography.caption,
                color = colors.accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xxs)
                    .clip(ImmichTheme.shapes.pill)
                    .background(colors.scrim)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
            )
        }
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
