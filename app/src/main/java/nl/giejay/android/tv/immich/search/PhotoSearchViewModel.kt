package nl.giejay.android.tv.immich.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.model.PhotoSearchRequest
import java.time.DateTimeException
import java.time.ZoneId
import javax.inject.Inject
import kotlin.random.Random

private const val SEARCH_DEBOUNCE_MS = 500L

data class PhotoSearchUiState(
    val filters: PhotoSearchFilters = PhotoSearchFilters(),
    val people: List<Person> = emptyList(),
    val peopleError: String? = null,
    /** Null until `/map/markers` has loaded. */
    val places: SearchPlaces? = null,
    val placesError: String? = null,
    val assets: List<Asset> = emptyList(),
    val nextPage: Int? = null,
    val searched: Boolean = false,
    val loading: Boolean = false,
    val invalidDate: Boolean = false,
    val error: String? = null,
    val returningAssetId: String? = null,
)

@HiltViewModel
class PhotoSearchViewModel @Inject constructor(
    private val repository: PhotoSearchRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(PhotoSearchUiState())
    val state = mutableState.asStateFlow()
    private var activeRequest: PhotoSearchRequest? = null
    private var searchJob: Job? = null
    private var pendingSearch: Job? = null
    private var placesJob: Job? = null

    init {
        viewModelScope.launch {
            repository.listPeople().fold(
                { error -> mutableState.update { it.copy(peopleError = error) } },
                { people -> mutableState.update { it.copy(people = people.sortedBy(Person::name)) } },
            )
        }
    }

    fun edit(updateFilters: (PhotoSearchFilters) -> PhotoSearchFilters) {
        val previous = state.value.filters
        val updated = updateFilters(previous)
        mutableState.update { it.copy(filters = updated, invalidDate = false) }
        if (previous != updated) {
            if (updated.text.isBlank() && !updated.hasActiveFilters()) resetResults() else scheduleSearch()
        }
    }

    private fun scheduleSearch() {
        pendingSearch?.cancel()
        pendingSearch = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            pendingSearch = null
            submit()
        }
    }

    /**
     * Fetches every geotagged photo for the Places sheet. Called when that sheet opens rather than
     * with the screen, because `/map/markers` grows with the library; a failed load retries next time.
     */
    fun loadPlaces() {
        val loaded = state.value.places != null && state.value.placesError == null
        if (loaded || placesJob?.isActive == true) return
        placesJob = viewModelScope.launch {
            repository.listMapMarkers().fold(
                { error -> mutableState.update { it.copy(places = SearchPlaces(), placesError = error) } },
                { markers ->
                    val places = searchPlaces(markers, Random.Default)
                    mutableState.update { it.copy(places = places, placesError = null) }
                },
            )
        }
    }

    /**
     * Nothing left to search for: drop the previous results instead of searching with no criteria,
     * which would list the whole library, and show the suggestions again.
     */
    private fun resetResults() {
        pendingSearch?.cancel()
        searchJob?.cancel()
        activeRequest = null
        mutableState.update {
            it.copy(
                assets = emptyList(),
                nextPage = null,
                searched = false,
                loading = false,
                error = null,
                returningAssetId = null,
            )
        }
    }

    fun submit() {
        pendingSearch?.cancel()
        val request = validRequest() ?: return
        searchJob?.cancel()
        activeRequest = request
        mutableState.update { it.copy(assets = emptyList(), searched = true, nextPage = null, returningAssetId = null) }
        load(request)
    }

    fun restoreFocusTo(assetId: String) {
        pendingSearch?.cancel()
        mutableState.update { it.copy(returningAssetId = assetId) }
    }

    fun clearRestoredFocus() {
        mutableState.update { it.copy(returningAssetId = null) }
    }

    fun loadMore() {
        val request = activeRequest ?: return
        val page = state.value.nextPage ?: return
        // After a failed page, wait for a new search instead of retrying on every scroll frame.
        if (!state.value.loading && state.value.error == null) load(request.copy(page = page))
    }

    private fun validRequest(): PhotoSearchRequest? = try {
        state.value.filters.request(ZoneId.systemDefault())
    } catch (_: DateTimeException) {
        invalidDate()
    } catch (_: IllegalArgumentException) {
        invalidDate()
    }

    private fun invalidDate(): Nothing? {
        mutableState.update { it.copy(invalidDate = true) }
        return null
    }

    private fun load(request: PhotoSearchRequest) {
        mutableState.update { it.copy(loading = true, error = null, invalidDate = false) }
        searchJob = viewModelScope.launch {
            val result = repository.findPhotos(request)
            ensureActive()
            result.fold(
                { error -> mutableState.update { it.copy(error = error, loading = false) } },
                { result ->
                    mutableState.update {
                        it.copy(
                            assets = (it.assets + result.items).distinctBy(Asset::id),
                            nextPage = result.nextPage?.toIntOrNull()?.takeIf { page -> page > request.page },
                            loading = false,
                        )
                    }
                },
            )
        }
    }
}
