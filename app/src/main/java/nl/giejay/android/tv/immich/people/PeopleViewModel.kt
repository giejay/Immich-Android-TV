package nl.giejay.android.tv.immich.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.ui.theme.PersonModel
import java.util.UUID
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L

/**
 * How the picker was opened. [initiallySelectedIds] is the selection as it was at that moment:
 * toggling a person must not reorder the grid under the D-pad, so the selected-first grouping
 * stays fixed for the screen's lifetime.
 */
private data class PickerConfig(
    val type: SelectionType,
    val initiallySelectedIds: Set<String>,
)

private data class PeopleLoadState(
    val people: List<Person> = emptyList(),
    val photoCounts: Map<UUID, Int> = emptyMap(),
    val sortOrder: PeopleSortOrder = PeopleSortOrder.MOST_PHOTOS,
    val showHidden: Boolean = false,
    val hiddenCount: Int = 0,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PeopleViewModel @Inject constructor(
    private val repository: PeopleRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val loadState = MutableStateFlow(PeopleLoadState())
    private val pickerConfigFlow = MutableStateFlow<PickerConfig?>(null)

    private var loadJob: Job? = null

    private val selectedIdsFlow = pickerConfigFlow.flatMapLatest { config ->
        if (config != null) preferences.observe(SCREENSAVER_PEOPLE) else flowOf(emptySet())
    }

    val uiState: StateFlow<PeopleUiState> = combine(
        loadState,
        pickerConfigFlow,
        selectedIdsFlow,
    ) { state, pickerConfig, selectedIds ->
        buildUiState(state, pickerConfig, selectedIds, preferences.hostName)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = PeopleUiState(),
    )

    init {
        refresh()
    }

    fun configureSelection(selectionType: SelectionType?) {
        if (selectionType == null) {
            pickerConfigFlow.value = null
            return
        }
        // Called on every onCreateView; re-snapshotting here would unfreeze the picker's order.
        if (pickerConfigFlow.value?.type == selectionType) return
        pickerConfigFlow.value = PickerConfig(selectionType, preferences.get(SCREENSAVER_PEOPLE))
    }

    fun onAction(action: PeopleAction) {
        when (action) {
            is PeopleAction.SelectSort -> loadState.value = loadState.value.copy(sortOrder = action.order)
            PeopleAction.ToggleShowHidden -> {
                loadState.value = loadState.value.copy(showHidden = !loadState.value.showHidden)
                refresh()
            }
            is PeopleAction.ToggleSelection -> toggleSelection(action.personId)
            PeopleAction.Refresh -> refresh()
        }
    }

    /** Returns true if [personId] is now selected after toggling. */
    fun toggleSelection(personId: String): Boolean {
        val current = preferences.get(SCREENSAVER_PEOPLE)
        val nowSelected = personId !in current
        preferences.save(SCREENSAVER_PEOPLE, if (nowSelected) current + personId else current - personId)
        return nowSelected
    }

    private fun refresh() {
        loadJob?.cancel()
        val withHidden = loadState.value.showHidden
        loadState.value = loadState.value.copy(isLoading = true, errorMessage = null)
        loadJob = viewModelScope.launch {
            repository.loadPeople(withHidden = withHidden).fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(isLoading = false, errorMessage = error)
                },
                ifRight = { page ->
                    loadState.value = loadState.value.copy(
                        people = page.people,
                        photoCounts = page.photoCounts,
                        hiddenCount = page.hiddenCount,
                        isLoading = false,
                        errorMessage = null,
                    )
                },
            )
        }
    }
}

private fun buildUiState(
    state: PeopleLoadState,
    pickerConfig: PickerConfig?,
    selectedIds: Set<String>,
    hostName: String,
): PeopleUiState {
    val selectionType = pickerConfig?.type
    val visible = state.people.filter { state.showHidden || !it.isHidden }
    val named = visible.filterNot { it.name.isNullOrBlank() }
    val unnamedCount = visible.count { it.name.isNullOrBlank() }
    val sorted = sortPeople(
        people = named,
        photoCounts = state.photoCounts,
        sortOrder = state.sortOrder,
        selectionMode = selectionType != null,
        selectedIds = pickerConfig?.initiallySelectedIds ?: emptySet(),
    )
    val items = sorted.map { person ->
        PersonGridItem(
            person = PersonModel(
                id = person.id.toString(),
                name = person.name.orEmpty(),
                thumbnailUrl = ApiUtil.getPersonThumbnail(hostName, person.id.toString()),
                selected = selectionType != null && person.id.toString() in selectedIds,
                photoCount = state.photoCounts[person.id],
            ),
            isHidden = person.isHidden,
        )
    }
    return PeopleUiState(
        items = items,
        totalCount = named.size,
        unnamedCount = unnamedCount,
        hiddenCount = state.hiddenCount,
        sortOrder = state.sortOrder,
        showHidden = state.showHidden,
        selectionType = selectionType,
        selectedCount = selectedIds.size,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
    )
}

private fun sortPeople(
    people: List<Person>,
    photoCounts: Map<UUID, Int>,
    sortOrder: PeopleSortOrder,
    selectionMode: Boolean,
    selectedIds: Set<String>,
): List<Person> {
    val sorted = if (sortOrder == PeopleSortOrder.NAME_ASC) {
        people.sortedBy { it.name.orEmpty().lowercase() }
    } else {
        people.sortedByDescending { photoCounts[it.id] ?: 0 }
    }
    if (!selectionMode) return sorted
    val (selected, unselected) = sorted.partition { it.id.toString() in selectedIds }
    return selected + unselected
}
