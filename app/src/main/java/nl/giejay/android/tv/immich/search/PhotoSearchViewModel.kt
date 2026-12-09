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

private const val SEARCH_DEBOUNCE_MS = 500L

data class PhotoSearchUiState(
    val filters: PhotoSearchFilters = PhotoSearchFilters(),
    val people: List<Person> = emptyList(),
    val peopleError: String? = null,
    val countries: List<String> = emptyList(),
    val states: List<String> = emptyList(),
    val cities: List<String> = emptyList(),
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

    init {
        viewModelScope.launch {
            repository.listPeople().fold(
                { error -> mutableState.update { it.copy(peopleError = error) } },
                { people -> mutableState.update { it.copy(people = people.sortedBy(Person::name)) } },
            )
            loadPlaces()
        }
    }

    fun edit(updateFilters: (PhotoSearchFilters) -> PhotoSearchFilters) {
        val previous = state.value.filters
        val updated = updateFilters(previous)
        mutableState.update { it.copy(filters = updated, invalidDate = false) }
        if (previous.country != updated.country || previous.state != updated.state) {
            viewModelScope.launch { loadPlaces(updated.country, updated.state) }
        }
        if (previous != updated) {
            if (previous.hasActiveFilters() && !updated.hasActiveFilters() && updated.text.isBlank()) submit()
            else scheduleSearch(updated)
        }
    }

    private fun scheduleSearch(filters: PhotoSearchFilters) {
        pendingSearch?.cancel()
        if (filters.text.isBlank() && !filters.hasActiveFilters()) return
        pendingSearch = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            pendingSearch = null
            submit()
        }
    }

    private suspend fun loadPlaces(country: String? = null, state: String? = null) {
        var error: String? = null
        fun suggestions(result: arrow.core.Either<String, List<String>>): List<String> = result.fold(
            { message -> error = error ?: message; emptyList() },
            { it },
        )
        val countries = suggestions(repository.listSuggestions("country"))
        val states = if (country.isNullOrBlank()) {
            emptyList()
        } else {
            suggestions(repository.listSuggestions("state", country))
        }
        val cities = if (country.isNullOrBlank()) {
            emptyList()
        } else {
            suggestions(repository.listSuggestions("city", country, state))
        }
        mutableState.update { it.copy(countries = countries, states = states, cities = cities, placesError = error) }
    }

    fun clear() {
        pendingSearch?.cancel()
        searchJob?.cancel()
        activeRequest = null
        mutableState.update { PhotoSearchUiState(people = it.people, peopleError = it.peopleError) }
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
        if (!state.value.loading) load(request.copy(page = page))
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
