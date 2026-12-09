package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

internal enum class PhotoSearchFilterPanel(@StringRes val title: Int) {
    PEOPLE(R.string.people),
    DATE(R.string.search_date),
    PLACES(R.string.search_places),
    MEDIA(R.string.search_media),
}

private enum class DatePreset(@StringRes val title: Int) {
    ANY(R.string.search_date_any),
    LAST_7_DAYS(R.string.search_date_last_7_days),
    LAST_30_DAYS(R.string.search_date_last_30_days),
    THIS_YEAR(R.string.search_date_this_year),
    LAST_YEAR(R.string.search_date_last_year),
}

private const val LAST_7_DAYS_OFFSET = 6L
private const val LAST_30_DAYS_OFFSET = 29L

@Composable
internal fun FilterSideSheet(
    panel: PhotoSearchFilterPanel,
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                modifier = Modifier.fillMaxHeight().width(440.dp),
                color = ImmichTheme.colors.surface,
                shape = ImmichTheme.shapes.card,
            ) {
                Column(
                    Modifier.padding(ImmichTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
                ) {
                    Text(
                        stringResource(panel.title),
                        style = ImmichTheme.typography.title,
                        color = ImmichTheme.colors.onSurface,
                    )
                    Box(Modifier.weight(1f)) {
                        when (panel) {
                            PhotoSearchFilterPanel.PEOPLE -> PeopleOptions(state, onEdit)
                            PhotoSearchFilterPanel.DATE -> DateOptions(state.filters, onEdit)
                            PhotoSearchFilterPanel.PLACES -> PlacesOptions(state, onEdit)
                            PhotoSearchFilterPanel.MEDIA -> MediaOptions(state.filters, onEdit)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
                        if (state.filters.hasActiveFilters()) {
                            TvPillButton(stringResource(R.string.search_clear_filters), onClear)
                        }
                        TvPillButton(stringResource(R.string.search_people_done), onDismiss, emphasized = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeopleOptions(state: PhotoSearchUiState, onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        state.peopleError?.let { error -> item { SearchLabel(error) } }
        items(state.people, key = { "person-${it.id}" }) { person ->
            TvChip(
                label = person.name.orEmpty(),
                selected = person.id in state.filters.people,
                onClick = {
                    onEdit { current ->
                        current.copy(
                            people = if (person.id in current.people) {
                                current.people - person.id
                            } else {
                                current.people + person.id
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DateOptions(filters: PhotoSearchFilters, onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        DatePreset.entries.forEach { preset ->
            val range = preset.range()
            val selected = filters.from == range.first && filters.to == range.second
            TvChip(
                stringResource(preset.title),
                selected,
                { onEdit { it.copy(from = range.first, to = range.second) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun DatePreset.range(): Pair<String, String> {
    val today = LocalDate.now()
    return when (this) {
        DatePreset.ANY -> "" to ""
        DatePreset.LAST_7_DAYS -> today.minusDays(LAST_7_DAYS_OFFSET).toString() to today.toString()
        DatePreset.LAST_30_DAYS -> today.minusDays(LAST_30_DAYS_OFFSET).toString() to today.toString()
        DatePreset.THIS_YEAR -> today.withDayOfYear(1).toString() to today.toString()
        DatePreset.LAST_YEAR -> {
            val yearStart = today.minusYears(1).withDayOfYear(1)
            yearStart.toString() to yearStart.plusYears(1).minusDays(1).toString()
        }
    }
}

@Composable
private fun PlacesOptions(state: PhotoSearchUiState, onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        item { Text(stringResource(R.string.search_country), color = ImmichTheme.colors.onSurface) }
        items(state.countries, key = { "country-$it" }) { value ->
            TvChip(
                value,
                state.filters.country == value,
                { onEdit { it.copy(country = value, state = "", city = "") } },
                Modifier.fillMaxWidth(),
            )
        }
        item { Text(stringResource(R.string.search_region), color = ImmichTheme.colors.onSurface) }
        items(state.states, key = { "state-$it" }) { value ->
            TvChip(
                value,
                state.filters.state == value,
                { onEdit { it.copy(state = value, city = "") } },
                Modifier.fillMaxWidth(),
            )
        }
        item { Text(stringResource(R.string.search_city), color = ImmichTheme.colors.onSurface) }
        items(state.cities, key = { "city-$it" }) { value ->
            TvChip(value, state.filters.city == value, { onEdit { it.copy(city = value) } }, Modifier.fillMaxWidth())
        }
        state.placesError?.let { error -> item { SearchLabel(error) } }
    }
}

@Composable
private fun MediaOptions(filters: PhotoSearchFilters, onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs)) {
        SearchMedia.entries.forEach { type ->
            TvChip(
                stringResource(type.title),
                filters.media == type,
                { onEdit { it.copy(media = type) } },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun dateFilterLabel(filters: PhotoSearchFilters): String {
    if (filters.from.isBlank() && filters.to.isBlank()) return stringResource(R.string.search_date)
    val selectedPreset = DatePreset.entries.firstOrNull { it.range() == (filters.from to filters.to) }
    val value = if (selectedPreset == null) {
        listOf(filters.from, filters.to).filter(String::isNotBlank).joinToString(" – ")
    } else {
        stringResource(selectedPreset.title)
    }
    return stringResource(R.string.search_filter_value, stringResource(R.string.search_date), value)
}

@Composable
internal fun placesFilterLabel(filters: PhotoSearchFilters): String {
    val place = filters.city.ifBlank { filters.state }.ifBlank { filters.country }
    return if (place.isBlank()) stringResource(R.string.search_places)
    else stringResource(R.string.search_filter_value, stringResource(R.string.search_places), place)
}
