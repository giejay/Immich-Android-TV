package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
internal fun PlacesOptions(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    val filters = state.filters
    val initialField = filters.nextPlaceField()
    var activeField by remember { mutableStateOf(initialField) }
    var query by remember { mutableStateOf("") }
    val focusRequesters = remember { PlaceField.entries.associateWith { FocusRequester() } }
    val options = state.placeSuggestions(activeField)
    val filteredOptions = options.filter { it.contains(query.trim(), ignoreCase = true) }
    val cityNeedsQuery = activeField == PlaceField.CITY && filters.state.isBlank() && query.trim().length < 2

    LaunchedEffect(activeField) { focusRequesters.getValue(activeField).requestFocus() }

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm),
    ) {
        PlaceFieldsRow(
            filters = filters,
            activeField = activeField,
            query = query,
            focusRequesters = focusRequesters,
            onFocus = { field -> if (activeField != field) { activeField = field; query = "" } },
            onQueryChange = { query = it },
            onClear = { field ->
                query = ""
                activeField = field
                onEdit { it.clearPlaceValue(field) }
            },
        )
        PlaceHelpMessage(state.placesError, activeField, filters, cityNeedsQuery)
        PlaceSuggestions(
            options = filteredOptions,
            activeField = activeField,
            filters = filters,
            visible = !cityNeedsQuery,
            onSelect = { value ->
                onEdit { it.selectPlace(activeField, value) }
                query = ""
                activeField = activeField.nextAfterSelection()
            },
        )
    }
}

@Composable
private fun PlaceFieldsRow(
    filters: PhotoSearchFilters,
    activeField: PlaceField,
    query: String,
    focusRequesters: Map<PlaceField, FocusRequester>,
    onFocus: (PlaceField) -> Unit,
    onQueryChange: (String) -> Unit,
    onClear: (PlaceField) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        PlaceField.entries.forEach { field ->
            PlaceSelectorField(
                field = field,
                selectedValue = filters.valueFor(field),
                active = field == activeField,
                query = query,
                enabled = field == PlaceField.COUNTRY || filters.country.isNotBlank(),
                focusRequester = focusRequesters.getValue(field),
                modifier = Modifier.weight(1f),
                onFocus = { onFocus(field) },
                onQueryChange = onQueryChange,
                onClear = { onClear(field) },
            )
        }
    }
}

@Composable
private fun PlaceHelpMessage(
    error: String?,
    activeField: PlaceField,
    filters: PhotoSearchFilters,
    cityNeedsQuery: Boolean,
) {
    val message = when {
        error != null -> error
        activeField != PlaceField.COUNTRY && filters.country.isBlank() ->
            stringResource(R.string.search_place_choose_country)
        cityNeedsQuery -> stringResource(R.string.search_place_type_to_filter_cities)
        else -> null
    } ?: return
    Text(
        text = message,
        style = ImmichTheme.typography.caption,
        color = if (error != null) ImmichTheme.colors.danger else ImmichTheme.colors.muted,
    )
}

@Composable
private fun PlaceSuggestions(
    options: List<String>,
    activeField: PlaceField,
    filters: PhotoSearchFilters,
    visible: Boolean,
    onSelect: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        if (visible) {
            items(options, key = { "${activeField.name}-$it" }) { value ->
                TvChip(
                    label = value,
                    selected = filters.valueFor(activeField) == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (options.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.search_place_no_matches),
                        style = ImmichTheme.typography.caption,
                        color = ImmichTheme.colors.muted,
                    )
                }
            }
        }
    }
}

private fun PhotoSearchFilters.selectPlace(field: PlaceField, value: String): PhotoSearchFilters = when (field) {
    PlaceField.COUNTRY -> copy(country = value, state = "", city = "")
    PlaceField.REGION -> copy(state = value, city = "")
    PlaceField.CITY -> copy(city = value)
}

private fun PhotoSearchFilters.clearPlaceValue(field: PlaceField): PhotoSearchFilters = when (field) {
    PlaceField.COUNTRY -> copy(country = "", state = "", city = "")
    PlaceField.REGION -> copy(state = "", city = "")
    PlaceField.CITY -> copy(city = "")
}

private fun PhotoSearchFilters.valueFor(field: PlaceField): String = when (field) {
    PlaceField.COUNTRY -> country
    PlaceField.REGION -> state
    PlaceField.CITY -> city
}

private fun PhotoSearchUiState.placeSuggestions(field: PlaceField): List<String> = when (field) {
    PlaceField.COUNTRY -> countries
    PlaceField.REGION -> states
    PlaceField.CITY -> cities
}

private fun PhotoSearchFilters.nextPlaceField(): PlaceField = when {
    country.isBlank() -> PlaceField.COUNTRY
    state.isBlank() -> PlaceField.REGION
    else -> PlaceField.CITY
}

private fun PlaceField.nextAfterSelection(): PlaceField = when (this) {
    PlaceField.COUNTRY -> PlaceField.REGION
    PlaceField.REGION -> PlaceField.CITY
    PlaceField.CITY -> PlaceField.CITY
}
