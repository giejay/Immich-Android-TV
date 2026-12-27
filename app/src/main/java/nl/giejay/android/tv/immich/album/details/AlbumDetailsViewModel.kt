package nl.giejay.android.tv.immich.album.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.album.RandomAlbumAssetLoader
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.GROUP_BY_DAY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PHOTOS_SORTING_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L
private const val PAGE_SIZE = 50

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlbumDetailsViewModel @Inject constructor(
    private val repository: AlbumRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val paramsFlow = MutableStateFlow<AlbumParams?>(null)
    private val loadState = MutableStateFlow(AlbumAssetsLoadState())

    private var currentPage = 1
    private var activeSettings: AlbumQuerySettings? = null
    private var randomLoader: RandomAlbumAssetLoader? = null
    private var loadJob: Job? = null

    private val querySettingsFlow = paramsFlow.filterNotNull().flatMapLatest { params ->
        combine(
            preferences.observe(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName)),
            preferences.observe(FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName)),
            preferences.observe(FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(params.albumId)),
        ) { sort, contentType, favoritesOnly ->
            AlbumQuerySettings(sort, contentType, favoritesOnly)
        }
    }

    private val displaySettingsFlow = paramsFlow.filterNotNull().flatMapLatest { params ->
        combine(
            preferences.observe(SCREENSAVER_ALBUMS),
            preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
            preferences.observe(GROUP_BY_DAY_FOR_SPECIFIC_ALBUM(params.albumId)),
        ) { screensaverAlbums, loadEdited, groupByDay ->
            AlbumDisplaySettings(params.albumId in screensaverAlbums, loadEdited, groupByDay)
        }
    }

    val uiState: StateFlow<AlbumDetailsUiState> = combine(
        paramsFlow.filterNotNull(),
        querySettingsFlow,
        loadState,
        displaySettingsFlow,
    ) { params, settings, state, display ->
        buildDetailsUiState(
            params = params,
            settings = settings,
            state = state,
            display = display,
            hostName = preferences.hostName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AlbumDetailsUiState(),
    )

    fun initialize(albumId: String, albumName: String) {
        if (paramsFlow.value?.albumId == albumId) return
        val params = AlbumParams(albumId, albumName)
        paramsFlow.value = params
        val initialSettings = AlbumQuerySettings(
            sortOrder = preferences.get(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(albumId, albumName)),
            contentType = preferences.get(FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(albumId, albumName)),
            favoritesOnly = preferences.get(FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(albumId)),
        )
        loadFromStart(params, initialSettings)
    }

    fun onAction(action: AlbumDetailsAction) {
        val params = paramsFlow.value ?: return
        when (action) {
            AlbumDetailsAction.CycleSort -> cycleSort(params)
            AlbumDetailsAction.CycleContentType -> updateQuery(params) { settings ->
                val pref = FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName)
                val entries = ContentType.entries
                val next = entries[(entries.indexOf(preferences.get(pref)) + 1) % entries.size]
                preferences.save(pref, next)
                settings.copy(contentType = next)
            }
            AlbumDetailsAction.ToggleFavoritesOnly -> updateQuery(params) { settings ->
                val pref = FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(params.albumId)
                val next = !preferences.get(pref)
                preferences.save(pref, next)
                settings.copy(favoritesOnly = next)
            }
            AlbumDetailsAction.ToggleUseAsScreensaver -> {
                val current = preferences.get(SCREENSAVER_ALBUMS)
                val updated = if (params.albumId in current) current - params.albumId else current + params.albumId
                preferences.save(SCREENSAVER_ALBUMS, updated)
            }
            AlbumDetailsAction.LoadMore -> loadNextPage()
            AlbumDetailsAction.Refresh -> activeSettings?.let { loadFromStart(params, it) }
        }
    }

    fun currentAssets(): List<Asset> = loadState.value.assets

    /** Only a new order reloads the album; switching the day headers reuses the loaded assets. */
    private fun cycleSort(params: AlbumParams) {
        val sortPref = PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName)
        val groupPref = GROUP_BY_DAY_FOR_SPECIFIC_ALBUM(params.albumId)
        val current = AlbumSortStep(preferences.get(sortPref), preferences.get(groupPref))
        val next = current.next()
        preferences.save(groupPref, next.groupByDay)
        if (next.order != current.order) {
            preferences.save(sortPref, next.order)
            updateQuery(params) { it.copy(sortOrder = next.order) }
        }
    }

    suspend fun loadMoreAssetsForSlider(): Pair<List<Asset>, Boolean> {
        val params = paramsFlow.value
        val settings = activeSettings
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

    private fun updateQuery(
        params: AlbumParams,
        transform: (AlbumQuerySettings) -> AlbumQuerySettings,
    ) {
        val current = activeSettings ?: return
        loadFromStart(params, transform(current))
    }

    private fun loadFromStart(params: AlbumParams, settings: AlbumQuerySettings) {
        loadJob?.cancel()
        activeSettings = settings
        currentPage = 1
        randomLoader = null
        loadState.value = loadState.value.copy(
            assets = emptyList(),
            hasMore = false,
            isLoading = true,
            isLoadingMore = false,
            errorMessage = null,
        )
        loadJob = viewModelScope.launch {
            val album = loadState.value.album ?: repository.loadAlbum(params.albumId).getOrNull()
            val heroId = loadState.value.heroAssetId ?: album?.albumThumbnailAssetId
            fetchPage(params, settings, page = 1).fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(
                        album = album,
                        heroAssetId = heroId,
                        isLoading = false,
                        errorMessage = error,
                    )
                },
                ifRight = { (assets, hasMore) ->
                    loadState.value = AlbumAssetsLoadState(
                        album = album,
                        assets = assets.distinctBy { it.id },
                        heroAssetId = heroId ?: assets.firstOrNull()?.id,
                        hasMore = hasMore,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                },
            )
        }
    }

    private fun loadNextPage() {
        val params = paramsFlow.value
        val settings = activeSettings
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
        loadState.update {
            it.copy(assets = it.assets + uniqueNew, hasMore = hasMore, isLoadingMore = false)
        }
        return uniqueNew
    }

    private suspend fun fetchPage(
        params: AlbumParams,
        settings: AlbumQuerySettings,
        page: Int,
    ) = if (settings.sortOrder == PhotosOrder.RANDOM) {
        val loader = randomLoader ?: RandomAlbumAssetLoader(
            albumAssetCount = { repository.loadAlbum(params.albumId).map { it.assetCount } },
            randomFetch = { size ->
                repository.loadRandomAlbumAssets(params.albumId, params.albumName, size, settings.contentType)
            },
            sweepFetch = {
                repository.loadAllAlbumAssets(
                    params.albumId,
                    params.albumName,
                    settings.contentType,
                    settings.favoritesOnly,
                )
            },
        ).also { randomLoader = it }
        loader.next(PAGE_SIZE).map { assets -> assets to !loader.exhausted }
    } else {
        repository.loadAlbumAssets(
            albumId = params.albumId,
            albumName = params.albumName,
            page = page,
            pageCount = PAGE_SIZE,
            order = settings.sortOrder,
            contentType = settings.contentType,
            favoritesOnly = settings.favoritesOnly,
        ).map { result -> result.assets to result.hasMore }
    }
}
