package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

internal fun LazyListScope.peopleOptions(
    state: PhotoSearchUiState,
    name: String?,
    onName: (String?) -> Unit,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
    onDone: () -> Unit,
) {
    item(key = "people-controls") {
        PeopleFilterControls(name != null, { onName(if (name == null) "" else null) }, onDone)
    }
    if (name != null) {
        item(key = "people-name") { SearchField(name, R.string.search_person_name, onEdit = onName) }
    }
    state.peopleError?.let { error -> item { SearchLabel(error) } }
    val people = state.people.filter { it.name.orEmpty().contains(name.orEmpty().trim(), ignoreCase = true) }
    items(people, key = { "person-${it.id}" }) { person ->
        TvChip(
            label = person.name.orEmpty(),
            selected = person.id in state.filters.people,
            onClick = {
                onEdit { current ->
                    val people = current.people
                    current.copy(people = if (person.id in people) people - person.id else people + person.id)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PeopleFilterControls(showingName: Boolean, onFind: () -> Unit, onDone: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.sm)) {
        TvPillButton(stringResource(R.string.search_people_done), onClick = onDone)
        TvChip(stringResource(R.string.search_person_name), selected = showingName, onClick = onFind)
    }
}
