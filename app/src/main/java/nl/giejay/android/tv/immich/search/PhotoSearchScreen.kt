package nl.giejay.android.tv.immich.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

/** Title, query field, filter bar and status line come before the result rows in the list. */
private const val ITEMS_BEFORE_RESULTS = 4

/** Rows left below the viewport when the next page starts loading. */
private const val LOAD_MORE_ROWS_AHEAD = 2

@Composable
fun PhotoSearchScreen(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onClearFilters: () -> Unit,
    onMore: () -> Unit,
    onAsset: (Asset) -> Unit,
    onFocusRestored: () -> Unit = {},
    onPlacesOpened: () -> Unit = {},
) {
    val space = ImmichTheme.spacing
    var panel by rememberSaveable { mutableStateOf<PhotoSearchFilterPanel?>(null) }
    BackHandler(enabled = panel != null) { panel = null }
    LaunchedEffect(panel) { if (panel == PhotoSearchFilterPanel.PLACES) onPlacesOpened() }
    val firstFilterFocus = remember { FocusRequester() }
    val restoreAssetId = state.returningAssetId
    val initialResultRow = state.assets.indexOfFirst { it.id == restoreAssetId }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (initialResultRow < 0) 0 else {
            ITEMS_BEFORE_RESULTS + initialResultRow / RESULT_COLUMNS
        },
    )
    val canLoadMore = state.nextPage != null && !state.loading && state.error == null
    LoadMoreNearEnd(listState, canLoadMore, state.assets.size, onMore)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = space.screenHorizontal).focusRestorer(),
            contentPadding = PaddingValues(vertical = space.screenVertical),
            verticalArrangement = Arrangement.spacedBy(space.md),
        ) {
            item { SearchHeader(state) }
            item { SearchQueryField(state.filters, firstFilterFocus, onEdit) }
            item { SearchFilterBar(state, panel, firstFilterFocus, onClearFilters) { panel = it } }
            item {
                SearchStatus(state) { suggestion ->
                    onEdit { it.copy(text = suggestion, mode = PhotoSearchMode.CONTEXT) }
                }
            }
            items(state.assets.chunked(RESULT_COLUMNS), key = { it.first().id }) { row ->
                SearchResultRow(row, restoreAssetId, onFocusRestored, onAsset)
            }
        }
        panel?.let { open ->
            FilterSideSheet(panel = open, state = state, onEdit = onEdit, onDismiss = { panel = null })
        }
    }
}

/**
 * Pages in more results as the user scrolls towards the end, instead of a "Load more" button.
 * Restarts per loaded page, so a first page that already fits on screen keeps pulling the next one.
 */
@Composable
private fun LoadMoreNearEnd(listState: LazyListState, canLoadMore: Boolean, loadedCount: Int, onMore: () -> Unit) {
    val loadMore by rememberUpdatedState(onMore)
    LaunchedEffect(listState, canLoadMore, loadedCount) {
        if (!canLoadMore) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 1 - LOAD_MORE_ROWS_AHEAD
        }.distinctUntilChanged().collect { nearEnd -> if (nearEnd) loadMore() }
    }
}

@Composable
private fun SearchHeader(state: PhotoSearchUiState) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md)) {
        Text(
            stringResource(R.string.photo_search),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        if (state.searched && state.assets.isNotEmpty()) {
            val count = state.assets.size
            Text(
                if (state.nextPage != null) "$count+" else count.toString(),
                style = ImmichTheme.typography.subtitle,
                color = ImmichTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun SearchStatus(state: PhotoSearchUiState, onSuggestion: (String) -> Unit) {
    when {
        state.invalidDate -> SearchLabel(stringResource(R.string.search_invalid_date))
        state.error != null -> SearchLabel(state.error)
        state.loading && state.assets.isEmpty() -> SearchLabel(stringResource(R.string.search_loading))
        state.searched && state.assets.isEmpty() -> SearchLabel(stringResource(R.string.search_no_results))
        state.searched -> SearchLabel(resultSummary(state), Modifier.testTag("photo_search_summary"))
        else -> SearchSuggestions(onSuggestion)
    }
}

@Composable
internal fun SearchLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = ImmichTheme.colors.muted, style = ImmichTheme.typography.subtitle)
}
