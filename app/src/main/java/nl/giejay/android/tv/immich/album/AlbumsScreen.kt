package nl.giejay.android.tv.immich.album

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val ALBUM_GRID_COLUMNS = 4

@Composable
fun AlbumsScreen(
    state: AlbumsUiState,
    onAction: (AlbumsAction) -> Unit,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val itemRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var lastFocusedAlbumId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .testTag("albums_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical)
            .focusEntryTarget {
                val targetId = lastFocusedAlbumId?.takeIf { id -> state.items.any { it.card.id == id } }
                    ?: state.items.firstOrNull()?.card?.id
                targetId?.let { itemRequesters[it] }
            },
    ) {
        AlbumsHeader(state = state)
        Spacer(modifier = Modifier.height(spacing.sm))
        AlbumsToolbar(state = state, onAction = onAction)
        Spacer(modifier = Modifier.height(spacing.md))

        when {
            state.isLoading && state.items.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.items.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.albums_error_title) },
                onRetry = { onAction(AlbumsAction.Refresh) },
            )
            state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.albums_empty),
                    style = ImmichTheme.typography.subtitle,
                    color = ImmichTheme.colors.muted,
                )
            }
            else -> AlbumsGrid(
                items = state.items,
                isPickerMode = state.selectionType != null,
                itemRequesters = itemRequesters,
                onFocusItem = { lastFocusedAlbumId = it },
                onClickItem = { item ->
                    if (state.selectionType != null) {
                        onAction(AlbumsAction.ToggleSelection(item.card.id))
                    } else {
                        onOpenAlbum(item.card.id, item.card.title)
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AlbumsHeader(state: AlbumsUiState) {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
    ) {
        Text(
            text = stringResource(R.string.albums),
            style = ImmichTheme.typography.display,
            color = colors.onBackground,
        )
        val countText = if (state.selectionType != null) {
            stringResource(R.string.albums_picker_subtitle, state.selectedCount)
        } else {
            state.totalCount.toString()
        }
        Text(
            text = countText,
            style = ImmichTheme.typography.subtitle,
            color = colors.muted,
        )
    }
}

@Composable
private fun AlbumsToolbar(
    state: AlbumsUiState,
    onAction: (AlbumsAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val filterRequesters = remember { AlbumFilter.entries.associateWith { FocusRequester() } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusEntryTarget { filterRequesters[state.filter] },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            TvChip(
                label = stringResource(R.string.albums_filter_all),
                selected = state.filter == AlbumFilter.ALL,
                onClick = { onAction(AlbumsAction.SelectFilter(AlbumFilter.ALL)) },
                modifier = Modifier
                    .focusRequester(filterRequesters.getValue(AlbumFilter.ALL))
                    .testTag("albums_filter_ALL"),
            )
            if (state.sharedCount > 0) {
                TvChip(
                    label = stringResource(R.string.albums_filter_mine, state.ownedCount),
                    selected = state.filter == AlbumFilter.OWNED,
                    onClick = { onAction(AlbumsAction.SelectFilter(AlbumFilter.OWNED)) },
                    modifier = Modifier
                        .focusRequester(filterRequesters.getValue(AlbumFilter.OWNED))
                        .testTag("albums_filter_OWNED"),
                )
                TvChip(
                    label = stringResource(R.string.albums_filter_shared, state.sharedCount),
                    selected = state.filter == AlbumFilter.SHARED,
                    onClick = { onAction(AlbumsAction.SelectFilter(AlbumFilter.SHARED)) },
                    modifier = Modifier
                        .focusRequester(filterRequesters.getValue(AlbumFilter.SHARED))
                        .testTag("albums_filter_SHARED"),
                )
            }
        }
        TvChip(
            label = stringResource(state.sortOrder.titleRes),
            selected = false,
            onClick = { onAction(AlbumsAction.CycleSort) },
            modifier = Modifier.testTag("albums_sort_chip"),
        )
    }
}

@Composable
private fun AlbumsGrid(
    items: List<AlbumGridItem>,
    isPickerMode: Boolean,
    itemRequesters: MutableMap<String, FocusRequester>,
    onFocusItem: (String) -> Unit,
    onClickItem: (AlbumGridItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val components = ImmichTheme.components
    val sharedBadge = stringResource(R.string.albums_shared_badge)

    LazyVerticalGrid(
        columns = GridCells.Fixed(ALBUM_GRID_COLUMNS),
        modifier = modifier.testTag("albums_grid"),
        contentPadding = PaddingValues(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.gridGap),
        verticalArrangement = Arrangement.spacedBy(spacing.gridGap),
    ) {
        itemsIndexed(items, key = { _, item -> item.card.id }) { _, item ->
            val subtitle = if (item.shared && !item.ownerName.isNullOrBlank()) {
                stringResource(R.string.albums_shared_by, item.ownerName, item.assetCount)
            } else {
                stringResource(R.string.album_item_count, item.assetCount)
            }
            val badge = when {
                isPickerMode && item.card.selected -> null
                item.shared -> sharedBadge
                else -> null
            }
            val cardModel = item.card.copy(subtitle = subtitle, badge = badge)
            val requester = itemRequesters.getOrPut(item.card.id) { FocusRequester() }
            components.MediaCard(
                model = cardModel,
                onClick = { onClickItem(item) },
                onFocus = { onFocusItem(item.card.id) },
                modifier = Modifier
                    .testTag("album_card_${item.card.id}")
                    .focusRequester(requester),
            )
        }
    }
}
