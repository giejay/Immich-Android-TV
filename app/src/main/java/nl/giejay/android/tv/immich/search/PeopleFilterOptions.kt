package nl.giejay.android.tv.immich.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.PersonModel

private const val PEOPLE_COLUMNS = 3

/** Named faces as a grid of avatars; OK toggles a person and the checkmark shows who is picked. */
@Composable
internal fun PeopleFilterOptions(
    state: PhotoSearchUiState,
    onEdit: ((PhotoSearchFilters) -> PhotoSearchFilters) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(PEOPLE_COLUMNS),
        contentPadding = PaddingValues(vertical = ImmichTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
    ) {
        state.peopleError?.let { error ->
            item(span = { GridItemSpan(maxLineSpan) }) { SearchLabel(error) }
        }
        items(state.people, key = { "person-${it.id}" }) { person ->
            ImmichTheme.components.PersonAvatar(
                model = person.toModel(selected = person.id in state.filters.people),
                onClick = { onEdit { it.togglePerson(person) } },
                modifier = Modifier.testTag("photo_search_person_${person.id}"),
            )
        }
    }
}

private fun Person.toModel(selected: Boolean) = PersonModel(
    id = id.toString(),
    name = name.orEmpty(),
    thumbnailUrl = ApiUtil.getPersonThumbnail(id),
    selected = selected,
)

internal fun PhotoSearchFilters.togglePerson(person: Person): PhotoSearchFilters =
    copy(people = if (person.id in people) people - person.id else people + person.id)
