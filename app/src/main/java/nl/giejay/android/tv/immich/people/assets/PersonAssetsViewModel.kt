package nl.giejay.android.tv.immich.people.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.album.details.AlbumDayGrouper
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.people.PeopleRepository
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import java.util.UUID
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L
private const val PAGE_SIZE = 100
private const val THUMBNAIL_FORMAT = "thumbnail"
private const val VIDEO_TYPE = "VIDEO"

private data class PersonParams(
    val personId: String,
    val personName: String,
)

private data class PersonQuerySettings(
    val sortOrder: PhotosOrder,
    val contentType: ContentType,
    val favoritesOnly: Boolean,
)

private data class PersonAssetsLoadState(
    val assets: List<Asset> = emptyList(),
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class PersonAssetsViewModel @Inject constructor(
    private val repository: PeopleRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val paramsFlow = MutableStateFlow<PersonParams?>(null)
    private val activeSettingsFlow = MutableStateFlow<PersonQuerySettings?>(null)
    private val loadState = MutableStateFlow(PersonAssetsLoadState())

    private var currentPage = 1
    private var loadJob: Job? = null

    val uiState: StateFlow<PersonAssetsUiState> = combine(
        paramsFlow.filterNotNull(),
        activeSettingsFlow.filterNotNull(),
        loadState,
        preferences.observe(SCREENSAVER_PEOPLE),
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
    ) { params, settings, state, screensaverPeople, loadEdited ->
        buildUiState(params, settings, state, screensaverPeople, loadEdited, preferences.hostName)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = PersonAssetsUiState(),
    )

    fun initialize(personId: String, personName: String) {
        if (paramsFlow.value?.personId == personId) return
        val params = PersonParams(personId, personName)
        paramsFlow.value = params
        loadFromStart(params, PersonQuerySettings(PhotosOrder.NEWEST_OLDEST, ContentType.ALL, false))
    }

    fun onAction(action: PersonAssetsAction) {
        val params = paramsFlow.value ?: return
        when (action) {
            PersonAssetsAction.CycleSort -> updateQuery(params) { settings ->
                val entries = PhotosOrder.entries
                val next = entries[(entries.indexOf(settings.sortOrder) + 1) % entries.size]
                settings.copy(sortOrder = next)
            }
            PersonAssetsAction.CycleContentType -> updateQuery(params) { settings ->
                val entries = ContentType.entries
                val next = entries[(entries.indexOf(settings.contentType) + 1) % entries.size]
                settings.copy(contentType = next)
            }
            PersonAssetsAction.ToggleFavoritesOnly -> updateQuery(params) { settings ->
                settings.copy(favoritesOnly = !settings.favoritesOnly)
            }
            PersonAssetsAction.ToggleUseInScreensaver -> toggleScreensaverPerson(params)
            PersonAssetsAction.LoadMore -> loadNextPage()
            PersonAssetsAction.Refresh -> activeSettingsFlow.value?.let { loadFromStart(params, it) }
        }
    }

    fun currentAssets(): List<Asset> = loadState.value.assets

    suspend fun loadMoreAssetsForSlider(): Pair<List<Asset>, Boolean> {
        val params = paramsFlow.value
        val settings = activeSettingsFlow.value
        if (params == null || settings == null || !loadState.value.hasMore) {
            return emptyList<Asset>() to false
        }
        return fetchPage(params, settings, currentPage + 1).fold(
            ifLeft = { emptyList<Asset>() to false },
            ifRight = { (incoming, hasMore) ->
                currentPage += 1
                val added = appendAssets(incoming, hasMore)
                added to (added.isNotEmpty() && hasMore)
            },
        )
    }

    private fun toggleScreensaverPerson(params: PersonParams) {
        val current = preferences.get(SCREENSAVER_PEOPLE)
        val updated = if (params.personId in current) current - params.personId else current + params.personId
        preferences.save(SCREENSAVER_PEOPLE, updated)
    }

    private fun updateQuery(params: PersonParams, transform: (PersonQuerySettings) -> PersonQuerySettings) {
        val current = activeSettingsFlow.value ?: return
        loadFromStart(params, transform(current))
    }

    private fun loadFromStart(params: PersonParams, settings: PersonQuerySettings) {
        loadJob?.cancel()
        activeSettingsFlow.value = settings
        currentPage = 1
        loadState.value = loadState.value.copy(
            assets = emptyList(),
            hasMore = false,
            isLoading = true,
            isLoadingMore = false,
            errorMessage = null,
        )
        loadJob = viewModelScope.launch {
            fetchPage(params, settings, page = 1).fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(isLoading = false, errorMessage = error)
                },
                ifRight = { (assets, hasMore) ->
                    loadState.value = PersonAssetsLoadState(
                        assets = assets.distinctBy { it.id },
                        hasMore = hasMore,
                        isLoading = false,
                    )
                },
            )
        }
    }

    private fun loadNextPage() {
        val params = paramsFlow.value
        val settings = activeSettingsFlow.value
        val current = loadState.value
        val canLoadMore = !current.isLoading && !current.isLoadingMore && current.hasMore
        if (params == null || settings == null || !canLoadMore) {
            return
        }
        loadState.value = current.copy(isLoadingMore = true)
        loadJob = viewModelScope.launch {
            fetchPage(params, settings, currentPage + 1).fold(
                ifLeft = { loadState.value = loadState.value.copy(isLoadingMore = false) },
                ifRight = { (incoming, hasMore) ->
                    currentPage += 1
                    appendAssets(incoming, hasMore)
                },
            )
        }
    }

    private fun appendAssets(incoming: List<Asset>, hasMore: Boolean): List<Asset> {
        val existingIds = loadState.value.assets.mapTo(HashSet()) { it.id }
        val uniqueNew = incoming.filter { existingIds.add(it.id) }
        loadState.value = loadState.value.copy(
            assets = loadState.value.assets + uniqueNew,
            // A page without new assets means paging has nothing left to add; keeping hasMore
            // would make the grid prefetch the same page forever.
            hasMore = hasMore && uniqueNew.isNotEmpty(),
            isLoadingMore = false,
        )
        return uniqueNew
    }

    private suspend fun fetchPage(
        params: PersonParams,
        settings: PersonQuerySettings,
        page: Int,
    ): Either<String, Pair<List<Asset>, Boolean>> {
        val personId = runCatching { UUID.fromString(params.personId) }.getOrNull()
            ?: return Either.Left("This person could not be opened")
        return repository.loadPersonAssets(
            personId = personId,
            page = page,
            pageCount = PAGE_SIZE,
            order = settings.sortOrder,
            contentType = settings.contentType,
            favoritesOnly = settings.favoritesOnly,
        ).map { it.assets to it.hasMore }
    }
}

private fun buildUiState(
    params: PersonParams,
    settings: PersonQuerySettings,
    state: PersonAssetsLoadState,
    screensaverPeople: Set<String>,
    loadEdited: Boolean,
    hostName: String,
): PersonAssetsUiState {
    val videoCount = state.assets.count { it.type.equals(VIDEO_TYPE, ignoreCase = true) }
    val photoCount = state.assets.size - videoCount
    val dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = settings.sortOrder != PhotosOrder.RANDOM,
        thumbnailUrlFor = { asset ->
            ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, loadEdited)
        },
    )
    return PersonAssetsUiState(
        personId = params.personId,
        personName = params.personName,
        avatarUrl = ApiUtil.getPersonThumbnail(hostName, params.personId),
        photoCount = photoCount,
        videoCount = videoCount,
        dateRangeLabel = AlbumDayGrouper.formatDateRange(state.assets),
        locationLabel = AlbumDayGrouper.primaryLocation(state.assets),
        sortOrder = settings.sortOrder,
        contentType = settings.contentType,
        favoritesOnly = settings.favoritesOnly,
        isScreensaverPerson = params.personId in screensaverPeople,
        dayGroups = dayGroups,
        hasMore = state.hasMore,
        isLoading = state.isLoading,
        isLoadingMore = state.isLoadingMore,
        errorMessage = state.errorMessage,
    )
}
