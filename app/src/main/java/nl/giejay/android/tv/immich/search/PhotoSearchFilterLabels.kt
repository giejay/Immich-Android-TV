package nl.giejay.android.tv.immich.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Names shown on the People chip before the rest collapse into "+N". */
private const val PEOPLE_NAMES_SHOWN = 2

/** The value a filter chip shows after its name, or null while the filter is off. */
@Composable
internal fun filterValue(panel: PhotoSearchFilterPanel, state: PhotoSearchUiState): String? = when (panel) {
    PhotoSearchFilterPanel.PEOPLE -> peopleValue(state)
    PhotoSearchFilterPanel.DATE -> dateValue(state.filters)
    PhotoSearchFilterPanel.PLACES -> placesValue(state.filters)
    PhotoSearchFilterPanel.MEDIA -> state.filters.media
        .takeIf { it != SearchMedia.ALL }
        ?.let { stringResource(it.title) }
}

@Composable
private fun peopleValue(state: PhotoSearchUiState): String? {
    val selected = state.filters.people
    if (selected.isEmpty()) return null
    val names = state.people.filter { it.id in selected }.mapNotNull { it.name?.takeIf(String::isNotBlank) }
    val shown = names.take(PEOPLE_NAMES_SHOWN).joinToString(", ")
    val hidden = selected.size - names.take(PEOPLE_NAMES_SHOWN).size
    return when {
        shown.isEmpty() -> selected.size.toString()
        hidden > 0 -> stringResource(R.string.search_people_more, shown, hidden)
        else -> shown
    }
}

@Composable
internal fun dateValue(filters: PhotoSearchFilters): String? {
    val today = remember { LocalDate.now() }
    val locale = currentLocale()
    return when (val selection = dateSelection(filters, today)) {
        DateSelection.None -> null
        is DateSelection.Preset -> stringResource(selection.preset.title)
        is DateSelection.Year -> selection.year.toString()
        is DateSelection.Month -> LocalDate.of(selection.year, selection.month, 1)
            .format(DateTimeFormatter.ofPattern("MMM yyyy", locale))
        is DateSelection.Custom -> listOf(selection.from, selection.to).filter(String::isNotBlank).joinToString(" – ")
    }
}

internal fun placesValue(filters: PhotoSearchFilters): String? =
    filters.city.ifBlank { filters.state }.ifBlank { filters.country }.takeIf(String::isNotBlank)

@Composable
internal fun monthShortName(month: Int): String =
    java.time.Month.of(month).getDisplayName(TextStyle.SHORT, currentLocale())

@Composable
private fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

/** "50+ results for “birthday” · Lena, Amara · 2024": what the grid below is showing. */
@Composable
internal fun resultSummary(state: PhotoSearchUiState): String {
    val count = state.assets.size
    val countText = if (state.nextPage != null) "$count+" else count.toString()
    val results = pluralStringResource(R.plurals.search_result_count, count, countText)
    val query = state.filters.text.trim()
    val head = if (query.isEmpty()) results else stringResource(R.string.search_results_for, results, query)
    val values = PhotoSearchFilterPanel.entries.mapNotNull { filterValue(it, state) }
    return (listOf(head) + values).joinToString(" · ")
}
