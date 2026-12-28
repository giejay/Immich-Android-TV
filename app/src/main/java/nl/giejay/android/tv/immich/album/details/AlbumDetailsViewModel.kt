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
import nl.giejay.android.tv.immich.shared.prefs.PHOTO_LAYOUT_FOR_SPECIFIC_ALBUM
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
            preferences.observe(PHOTO_LAYOUT_FOR_SPECIFIC_ALBUM(params.albumId)),
        ) { screensaverAlbums, loadEdited, groupByDay, photoLayout ->
            AlbumDisplaySettings(params.albumId in screensaverAlbums, loadEdited, groupByDay, photoLayout)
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
            is AlbumDetailsAction.SelectSort -> updateQuery(params) { settings ->
                preferences.save(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName), action.order)
                settings.copy(sortOrder = action.order)
            }
            is AlbumDetailsAction.SelectContentType -> updateQuery(params) { settings ->
                preferences.save(FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName), action.type)
                settings.copy(contentType = action.type)
            }
            AlbumDetailsAction.ToggleFavoritesOnly -> updateQuery(params) { settings ->
                val pref = FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(params.albumId)
                val next = !preferences.get(pref)
                preferences.save(pref, next)
                settings.copy(favoritesOnly = next)
            }
            is AlbumDetailsAction.SelectPhotoLayout ->
                preferences.save(PHOTO_LAYOUT_FOR_SPECIFIC_ALBUM(params.albumId), action.layout)
            AlbumDetailsAction.ToggleGroupByDay -> {
                val pref = GROUP_BY_DAY_FOR_SPECIFIC_ALBUM(params.albumId)
                preferences.save(pref, !preferences.get(pref))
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

    /** Draws from the whole album, not only from the part that is loaded in the grid. */
    suspend fun startShuffle(): AlbumShuffle {
        val params = paramsFlow.value
        val settings = activeSettings
        val hasUnloadedAssets = loadState.value.hasMore
        val loader = if (params != null && settings != null && hasUnloadedAssets) {
            createRandomLoader(params, settings)
        } else {
            null
        }
        val firstAssets = loader?.next(PAGE_SIZE)?.getOrNull().orEmpty()
        // The grid already has the whole album, or it has all there is to play without a connection.
        if (loader == null || firstAssets.isEmpty()) return AlbumShuffle(currentAssets().shuffled())
        return AlbumShuffle(firstAssets) {
            loader.next(PAGE_SIZE).fold(
                ifLeft = { emptyList<Asset>() to false },
                ifRight = { assets -> assets to !loader.exhausted },
            )
        }
    }

    private fun updateQuery(
        params: AlbumParams,
        transform: (AlbumQuerySettings) -> AlbumQuerySettings,
    ) {
        val current = activeSettings ?: return
        val updated = transform(current)
        // Pressing the choice that is already active must not reload the album.
        if (updated != current) loadFromStart(params, updated)
    }

    private fun loadFromStart(params: AlbumParams, settings: AlbumQuerySettings) {
        loadJob?.cancel()
        activeSettings = settings
        currentPage = 1
        randomLoader = null
        // The loaded assets stay until the new ones arrive, so the grid is not swapped for a spinner.
        loadState.value = loadState.value.copy(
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
                        assets = emptyList(),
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
        val loader = randomLoader ?: createRandomLoader(params, settings).also { randomLoader = it }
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

    private fun createRandomLoader(params: AlbumParams, settings: AlbumQuerySettings) = RandomAlbumAssetLoader(
        albumAssetCount = { repository.loadAlbum(params.albumId).map { it.assetCount } },
        randomFetch = { size ->
            repository.loadRandomAlbumAssets(
                params.albumId,
                params.albumName,
                size,
                settings.contentType,
                settings.favoritesOnly,
            )
        },
        sweepFetch = {
            repository.loadAllAlbumAssets(
                params.albumId,
                params.albumName,
                settings.contentType,
                settings.favoritesOnly,
            )
        },
    )
}
