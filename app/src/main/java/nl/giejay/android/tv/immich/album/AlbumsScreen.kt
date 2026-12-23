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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ScrollToTopBackHandler
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvIconPill
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvSearchField
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
fun AlbumsScreen(
    state: AlbumsUiState,
    onAction: (AlbumsAction) -> Unit,
    onOpenAlbum: (albumId: String, albumTitle: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val itemRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var lastFocusedAlbumId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .testTag("albums_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(
                start = spacing.contentStart,
                end = spacing.contentEnd,
                top = spacing.screenVertical,
                bottom = spacing.screenVertical,
            )
            .focusEntryTarget {
                val targetId = lastFocusedAlbumId?.takeIf { id -> state.items.any { it.card.id == id } }
                    ?: state.items.firstOrNull()?.card?.id
                targetId?.let { itemRequesters[it] }
            },
    ) {
        AlbumsHeader(
            state = state,
            onAction = onAction,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        AlbumsToolbar(state = state, onAction = onAction)
        Spacer(modifier = Modifier.height(spacing.md))

        when {
            state.isLoading && state.items.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.items.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.albums_error_title) },
                onRetry = { onAction(AlbumsAction.Refresh) },
            )
            state.items.isEmpty() -> AlbumsEmptyState(query = state.searchQuery)
            else -> AlbumsGrid(
                state = state,
                itemRequesters = itemRequesters,
                lastFocusedAlbumId = lastFocusedAlbumId,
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
private fun AlbumsHeader(
    state: AlbumsUiState,
    onAction: (AlbumsAction) -> Unit,
) {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
        ) {
            Text(
                text = stringResource(R.string.albums),
                style = ImmichTheme.typography.display,
                color = colors.onBackground,
            )
            Text(
                text = if (state.selectionType != null) {
                    stringResource(R.string.albums_picker_subtitle, state.selectedCount)
                } else {
                    state.totalCount.toString()
                },
                style = ImmichTheme.typography.subtitle,
                color = colors.muted,
            )
        }
        TvSearchField(
            query = state.searchQuery,
            onQueryChange = { onAction(AlbumsAction.SetSearchQuery(it)) },
            placeholder = stringResource(R.string.albums_search_hint),
            testTag = "albums_search_field",
        )
    }
}

@Composable
private fun AlbumsEmptyState(query: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = if (query.isBlank()) {
                stringResource(R.string.albums_empty)
            } else {
                stringResource(R.string.albums_search_empty, query)
            },
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.muted,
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvChip(
                label = stringResource(state.sortOrder.titleRes),
                selected = false,
                leadingIcon = R.drawable.ic_bento_sort,
                onClick = { onAction(AlbumsAction.CycleSort) },
                modifier = Modifier.testTag("albums_sort_chip"),
            )
            TvIconPill(
                icon = R.drawable.ic_bento_grid,
                contentDescription = stringResource(R.string.albums_grid_density),
                selected = state.gridColumns != DEFAULT_ALBUM_GRID_COLUMNS,
                onClick = { onAction(AlbumsAction.ToggleGridDensity) },
                modifier = Modifier.testTag("albums_density_toggle"),
            )
        }
    }
}

/** Scrolls only when the item is off screen, and returns once it is laid out and can take focus. */
private suspend fun LazyGridState.scrollIntoView(index: Int) {
    withFrameNanos { } // The first layout has to be done before the visible items are known.
    if (layoutInfo.visibleItemsInfo.any { it.index == index }) return
    scrollToItem(index)
    withFrameNanos { }
}

@Composable
private fun AlbumsGrid(
    state: AlbumsUiState,
    itemRequesters: MutableMap<String, FocusRequester>,
    lastFocusedAlbumId: String?,
    onFocusItem: (String) -> Unit,
    onClickItem: (AlbumGridItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val gridState = rememberLazyGridState()
    var hasRestoredPosition by remember { mutableStateOf(false) }
    // Set only while an album is open: the grid takes focus when returning from it, but must leave
    // focus alone when it is recreated for another reason.
    var openedAlbumId by rememberSaveable { mutableStateOf<String?>(null) }

    val firstRequester = itemRequesters[state.items.firstOrNull()?.card?.id]

    ScrollToTopBackHandler(
        gridState = gridState,
        hasItems = state.items.isNotEmpty(),
        firstItemRequester = firstRequester,
    )

    LaunchedEffect(state.items) {
        if (hasRestoredPosition || state.items.isEmpty()) return@LaunchedEffect
        val targetId = openedAlbumId ?: lastFocusedAlbumId
        if (targetId == null) {
            hasRestoredPosition = true
            return@LaunchedEffect
        }
        val index = state.items.indexOfFirst { it.card.id == targetId }
        // Not in this list: try again when the list changes.
        if (index < 0) return@LaunchedEffect

        hasRestoredPosition = true
        gridState.scrollIntoView(index)
        if (openedAlbumId != null) {
            openedAlbumId = null
            runCatching { itemRequesters[targetId]?.requestFocus() }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(state.gridColumns),
        state = gridState,
        modifier = modifier.testTag("albums_grid"),
        contentPadding = PaddingValues(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.gridGap),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        items(state.items, key = { it.card.id }) { item ->
            val requester = itemRequesters.getOrPut(item.card.id) { FocusRequester() }
            AlbumPosterCard(
                item = item,
                isPickerMode = state.selectionType != null,
                onClick = {
                    if (state.selectionType == null) openedAlbumId = item.card.id
                    onClickItem(item)
                },
                onFocus = { onFocusItem(item.card.id) },
                modifier = Modifier
                    .testTag("album_card_${item.card.id}")
                    .focusRequester(requester),
            )
        }
    }
}
