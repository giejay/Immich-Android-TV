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
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.album.RandomAlbumAssetLoader
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PHOTOS_SORTING_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L
private const val PAGE_SIZE = 50
private const val THUMBNAIL_FORMAT = "thumbnail"
private const val HERO_FORMAT = "preview"
private const val VIDEO_TYPE = "VIDEO"

private data class AlbumParams(
    val albumId: String,
    val albumName: String,
)

private data class AlbumQuerySettings(
    val sortOrder: PhotosOrder,
    val contentType: ContentType,
    val favoritesOnly: Boolean,
)

private data class AlbumAssetsLoadState(
    val assets: List<Asset> = emptyList(),
    val heroAssetId: String? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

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

    val uiState: StateFlow<AlbumDetailsUiState> = combine(
        paramsFlow.filterNotNull(),
        querySettingsFlow,
        loadState,
        preferences.observe(SCREENSAVER_ALBUMS),
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
    ) { params, settings, state, screensaverAlbums, loadEdited ->
        buildDetailsUiState(
            params = params,
            settings = settings,
            state = state,
            isScreensaverAlbum = params.albumId in screensaverAlbums,
            hostName = preferences.hostName,
            loadEdited = loadEdited,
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
            AlbumDetailsAction.CycleSort -> updateQuery(params) { settings ->
                val pref = PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(params.albumId, params.albumName)
                val entries = PhotosOrder.entries
                val next = entries[(entries.indexOf(preferences.get(pref)) + 1) % entries.size]
                preferences.save(pref, next)
                settings.copy(sortOrder = next)
            }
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
            val heroId = loadState.value.heroAssetId
                ?: repository.loadAlbum(params.albumId).getOrNull()?.albumThumbnailAssetId
            fetchPage(params, settings, page = 1).fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(
                        heroAssetId = heroId,
                        isLoading = false,
                        errorMessage = error,
                    )
                },
                ifRight = { (assets, hasMore) ->
                    loadState.value = AlbumAssetsLoadState(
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
        loadState.value = loadState.value.copy(
            assets = loadState.value.assets + uniqueNew,
            hasMore = hasMore,
            isLoadingMore = false,
        )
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

private fun buildDetailsUiState(
    params: AlbumParams,
    settings: AlbumQuerySettings,
    state: AlbumAssetsLoadState,
    isScreensaverAlbum: Boolean,
    hostName: String,
    loadEdited: Boolean,
): AlbumDetailsUiState {
    val videoCount = state.assets.count { it.type.equals(VIDEO_TYPE, ignoreCase = true) }
    val photoCount = state.assets.size - videoCount
    val dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = settings.sortOrder != PhotosOrder.RANDOM,
        thumbnailUrlFor = { asset ->
            ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, loadEdited)
        },
    )
    return AlbumDetailsUiState(
        albumId = params.albumId,
        albumName = params.albumName,
        heroThumbnailUrl = ApiUtil.getThumbnailUrl(hostName, state.heroAssetId, HERO_FORMAT, loadEdited),
        photoCount = photoCount,
        videoCount = videoCount,
        dateRangeLabel = AlbumDayGrouper.formatDateRange(state.assets),
        locationLabel = AlbumDayGrouper.primaryLocation(state.assets),
        sortOrder = settings.sortOrder,
        contentType = settings.contentType,
        favoritesOnly = settings.favoritesOnly,
        isScreensaverAlbum = isScreensaverAlbum,
        dayGroups = dayGroups,
        totalLoadedCount = state.assets.size,
        hasMore = state.hasMore,
        isLoading = state.isLoading,
        isLoadingMore = state.isLoadingMore,
        errorMessage = state.errorMessage,
    )
}
