package nl.giejay.android.tv.immich.people

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.ui.theme.PersonModel

enum class PeopleSortOrder(@StringRes val titleRes: Int) {
    MOST_PHOTOS(R.string.people_sort_most_photos),
    NAME_ASC(R.string.people_sort_az),
}

@Immutable
data class PersonGridItem(
    val person: PersonModel,
    val isHidden: Boolean = false,
)

@Immutable
data class PeopleUiState(
    val items: List<PersonGridItem> = emptyList(),
    val totalCount: Int = 0,
    val unnamedCount: Int = 0,
    val hiddenCount: Int = 0,
    val sortOrder: PeopleSortOrder = PeopleSortOrder.MOST_PHOTOS,
    val showHidden: Boolean = false,
    val selectionType: SelectionType? = null,
    val selectedCount: Int = 0,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

sealed interface PeopleAction {
    data class SelectSort(val order: PeopleSortOrder) : PeopleAction
    data object ToggleShowHidden : PeopleAction
    data class ToggleSelection(val personId: String) : PeopleAction
    data object Refresh : PeopleAction
}
