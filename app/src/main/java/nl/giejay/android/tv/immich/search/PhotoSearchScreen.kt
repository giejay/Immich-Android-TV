package nl.giejay.android.tv.immich.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
fun PhotoSearchScreen(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onClearFilters: () -> Unit,
    onMore: () -> Unit,
    onAsset: (Asset) -> Unit,
    onFocusRestored: () -> Unit = {},
) {
    val filters = state.filters
    val space = ImmichTheme.spacing
    var panel by rememberSaveable { mutableStateOf<PhotoSearchFilterPanel?>(null) }
    BackHandler(enabled = panel != null) { panel = null }
    val firstFilterFocus = remember { FocusRequester() }
    val restoreAssetId = state.returningAssetId
    val initialResultRow = state.assets.indexOfFirst { it.id == restoreAssetId }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (initialResultRow < 0) 0 else 3 + initialResultRow / RESULT_COLUMNS,
    )
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = space.screenHorizontal).focusRestorer(),
            verticalArrangement = Arrangement.spacedBy(space.sm),
        ) {
            item { SearchQueryField(filters, firstFilterFocus, onEdit) }
            item { SearchFilterBar(panel, filters, firstFilterFocus, onClearFilters) { panel = it } }
            item { SearchStatus(state) }
            items(state.assets.chunked(RESULT_COLUMNS), key = { it.first().id }) { row ->
                SearchResultRow(row, restoreAssetId?.takeIf { it == state.returningAssetId }, onFocusRestored, onAsset)
            }
            if (state.nextPage != null) {
                item { TvPillButton(stringResource(R.string.search_more), onMore, enabled = !state.loading) }
            }
        }
        if (panel != null) {
            FilterSideSheet(
                panel = panel!!,
                state = state,
                onEdit = onEdit,
                onDismiss = { panel = null },
                onClear = {
                    panel = null
                    onClearFilters()
                },
            )
        }
    }
}

@Composable
private fun SearchFilterBar(
    panel: PhotoSearchFilterPanel?,
    filters: PhotoSearchFilters,
    firstFilterFocus: FocusRequester,
    onClearFilters: () -> Unit,
    onSelect: (PhotoSearchFilterPanel) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        items(PhotoSearchFilterPanel.entries, key = { it.name }) { option ->
            val label = when (option) {
                PhotoSearchFilterPanel.PEOPLE -> if (filters.people.isEmpty()) stringResource(option.title)
                    else stringResource(R.string.search_people_selected, filters.people.size)
                PhotoSearchFilterPanel.DATE -> dateFilterLabel(filters)
                PhotoSearchFilterPanel.PLACES -> placesFilterLabel(filters)
                PhotoSearchFilterPanel.MEDIA -> if (filters.media == SearchMedia.ALL) stringResource(option.title)
                    else stringResource(
                        R.string.search_filter_value,
                        stringResource(option.title),
                        stringResource(filters.media.title),
                    )
            }
            val modifier = if (option == PhotoSearchFilterPanel.PEOPLE) {
                Modifier.focusRequester(firstFilterFocus)
            } else {
                Modifier
            }
            TvChip(label, panel == option, { onSelect(option) }, modifier)
        }
        if (filters.hasActiveFilters()) {
            item { TvChip(stringResource(R.string.search_clear_filters), false, onClearFilters) }
        }
    }
}

@Composable
private fun SearchStatus(state: PhotoSearchUiState) {
    when {
        state.invalidDate -> SearchLabel(stringResource(R.string.search_invalid_date))
        state.loading -> SearchLabel(stringResource(R.string.search_loading))
        state.error != null -> SearchLabel(state.error)
        state.searched && state.assets.isEmpty() -> SearchLabel(stringResource(R.string.search_no_results))
    }
}

@Composable
internal fun SearchLabel(text: String) {
    Text(text, color = ImmichTheme.colors.onBackground, style = ImmichTheme.typography.body)
}
