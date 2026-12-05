package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private enum class FilterPanel(@StringRes val title: Int) {
    MODE(R.string.search_type),
    PEOPLE(R.string.people),
    DATE(R.string.search_date),
    PLACES(R.string.search_places),
    MEDIA(R.string.search_media),
}

private const val SEARCH_HEADER_ITEMS = 5

@Composable
fun PhotoSearchScreen(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onMore: () -> Unit,
    onAsset: (Asset) -> Unit,
    onFocusRestored: () -> Unit = {},
) {
    val filters = state.filters
    val space = ImmichTheme.spacing
    var panel by rememberSaveable { mutableStateOf<FilterPanel?>(null) }
    var personName by rememberSaveable { mutableStateOf("") }
    val restoreAssetId = remember { state.returningAssetId }
    val initialResultRow = state.assets.indexOfFirst { it.id == restoreAssetId }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (initialResultRow < 0) 0 else
            SEARCH_HEADER_ITEMS + initialResultRow / RESULT_COLUMNS,
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = space.screenHorizontal).focusRestorer(),
        verticalArrangement = Arrangement.spacedBy(space.sm),
    ) {
        item {
            val label = if (filters.mode == PhotoSearchMode.CONTEXT) R.string.search_query else filters.mode.title
            SearchField(filters.text, label, Modifier.testTag("photo_search_query")) {
                onEdit { current -> current.copy(text = it) }
            }
        }
        item { SearchFilterBar(panel) { panel = it.takeUnless { option -> panel == option } } }
        if (panel == FilterPanel.PEOPLE) {
            peopleOptions(state, personName, { personName = it }, onEdit)
        } else if (panel == FilterPanel.MODE) {
            item {
                SearchModeOptions(filters.mode) { mode ->
                    onEdit { it.copy(mode = mode) }
                    panel = null
                }
            }
        } else {
            item { FilterOptions(panel, filters, onEdit) }
        }
        item {
            SearchActions(
                onClear = {
                    panel = null
                    personName = ""
                    onClear()
                },
                onSubmit = {
                    panel = null
                    onSubmit()
                },
            )
        }
        item { SearchStatus(state) }
        items(state.assets.chunked(RESULT_COLUMNS), key = { it.first().id }) { row ->
            SearchResultRow(row, restoreAssetId?.takeIf { it == state.returningAssetId }, onFocusRestored, onAsset)
        }
        if (state.nextPage != null) {
            item {
                TvPillButton(stringResource(R.string.search_more), onMore, enabled = !state.loading)
            }
        }
    }
}

@Composable
private fun SearchFilterBar(panel: FilterPanel?, onSelect: (FilterPanel) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        items(FilterPanel.entries, key = { it.name }) { option ->
            TvChip(stringResource(option.title), panel == option, { onSelect(option) })
        }
    }
}

@Composable
private fun SearchActions(onClear: () -> Unit, onSubmit: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
        TvPillButton(stringResource(R.string.search_clear), onClick = onClear)
        TvPillButton(
            stringResource(R.string.photo_search),
            onClick = onSubmit,
            modifier = Modifier.testTag("photo_search_submit"),
            emphasized = true,
        )
    }
}

@Composable
private fun SearchModeOptions(selected: PhotoSearchMode, onSelect: (PhotoSearchMode) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        items(PhotoSearchMode.entries, key = { it.name }) { mode ->
            TvChip(
                label = stringResource(mode.title),
                selected = mode == selected,
                onClick = { onSelect(mode) },
                modifier = Modifier.testTag("photo_search_mode_${mode.name}"),
            )
        }
    }
}

@Composable
private fun FilterOptions(
    panel: FilterPanel?,
    filters: PhotoSearchFilters,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    when (panel) {
        FilterPanel.DATE -> Column {
            SearchField(filters.from, R.string.search_from) { onEdit { current -> current.copy(from = it) } }
            SearchField(filters.to, R.string.search_to) { onEdit { current -> current.copy(to = it) } }
        }
        FilterPanel.PLACES -> Column {
            SearchField(filters.country, R.string.search_country) { onEdit { current -> current.copy(country = it) } }
            SearchField(filters.state, R.string.search_region) { onEdit { current -> current.copy(state = it) } }
            SearchField(filters.city, R.string.search_city) { onEdit { current -> current.copy(city = it) } }
        }
        FilterPanel.MEDIA -> Column {
            SearchMedia.entries.forEach { type ->
                TvChip(stringResource(type.title), filters.media == type, { onEdit { it.copy(media = type) } })
            }
        }
        FilterPanel.MODE, FilterPanel.PEOPLE, null -> Unit
    }
}

private fun LazyListScope.peopleOptions(
    state: PhotoSearchUiState,
    name: String,
    onName: (String) -> Unit,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val filters = state.filters
    item { SearchField(name, R.string.search_person_name, onEdit = onName) }
    state.peopleError?.let { error -> item { SearchLabel(error) } }
    val matchingPeople = state.people.filter { it.name.orEmpty().contains(name.trim(), ignoreCase = true) }
    items(matchingPeople, key = { "person-${it.id}" }) { person ->
        val selected = person.id in filters.people
        TvChip(person.name.orEmpty(), selected, {
            onEdit { current ->
                val selectedPeople = current.people
                val updated = if (person.id in selectedPeople) {
                    selectedPeople - person.id
                } else {
                    selectedPeople + person.id
                }
                current.copy(people = updated)
            }
        })
    }
}

@Composable
private fun SearchField(
    value: String,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    onEdit: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onEdit,
        label = { Text(stringResource(label)) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
    )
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
private fun SearchLabel(text: String) {
    Text(text, color = ImmichTheme.colors.onBackground, style = ImmichTheme.typography.body)
}
