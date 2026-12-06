package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.giejay.android.tv.immich.album.details.AlbumDayGrouper
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO

private const val STOP_TIMEOUT_MS = 5000L
private const val PAGE_SIZE = 100
private const val THUMBNAIL_FORMAT = "thumbnail"

/** The pref values a feed query is built from; a change to any of them reloads from page one. */
private data class FeedPrefs(
    val sortOrder: PhotosOrder,
    val contentType: ContentType,
    val favoritesOnly: Boolean,
    val loadEdited: Boolean,
    val monthsBack: Int,
    val yearsBack: Int,
    val periodDays: Int,
    val excludedAlbumIds: Set<String>,
)

private data class FeedLimits(
    val monthsBack: Int,
    val yearsBack: Int,
    val periodDays: Int,
    val excludedAlbumIds: Set<String>,
)

private data class FeedLoadState(
    val assets: List<Asset> = emptyList(),
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * One feed's state and paging. Kept out of [AssetFeedsViewModel] so each source owns its own
 * query, page counter and page-load mutex while the ViewModel stays a thin registry.
 */
internal class AssetSourceController(
    private val source: AssetFeedSource,
    private val repository: AssetFeedRepository,
    private val preferences: AppPreferences,
    private val scope: CoroutineScope,
) {
    private val loadState = MutableStateFlow(FeedLoadState())
    private var activePrefs: FeedPrefs? = null
    private var currentPage = 1
    private var loadJob: Job? = null

    /** Serialises paging so the grid prefetch and the slideshow never fetch the same page twice. */
    private val pageLoadMutex = Mutex()

    private val feedPrefsFlow = combine(
        preferences.observe(ALL_ASSETS_SORTING),
        preferences.observe(FILTER_CONTENT_TYPE),
        preferences.observe(ALL_ASSETS_SHOW_FAVORITES_ONLY),
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
        combine(
            preferences.observe(RECENT_ASSETS_MONTHS_BACK),
            preferences.observe(SIMILAR_ASSETS_YEARS_BACK),
            preferences.observe(SIMILAR_ASSETS_PERIOD_DAYS),
            preferences.observe(EXCLUDE_ASSETS_IN_ALBUM),
        ) { months, years, period, excluded -> FeedLimits(months, years, period, excluded) },
    ) { sortOrder, contentType, favoritesOnly, loadEdited, limits ->
        FeedPrefs(
            sortOrder = if (source.supportsSort) sortOrder else PhotosOrder.NEWEST_OLDEST,
            contentType = contentType,
            favoritesOnly = favoritesOnly,
            loadEdited = loadEdited,
            monthsBack = limits.monthsBack,
            yearsBack = limits.yearsBack,
            periodDays = limits.periodDays,
            // Not part of the query (the repository reads it), but a new exclusion set must reload.
            excludedAlbumIds = limits.excludedAlbumIds,
        )
    }

    val uiState: StateFlow<AssetFeedUiState> = combine(loadState, feedPrefsFlow) { state, prefs ->
        buildUiState(source, state, prefs, preferences.hostName)
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AssetFeedUiState(source = source),
    )

    init {
        scope.launch {
            feedPrefsFlow.distinctUntilChanged().collect { prefs -> loadFromStart(prefs) }
        }
    }

    fun onAction(action: AssetFeedAction) {
        when (action) {
            AssetFeedAction.CycleSort -> nextSort()?.let { preferences.save(ALL_ASSETS_SORTING, it) }
            AssetFeedAction.CycleContentType ->
                preferences.save(FILTER_CONTENT_TYPE, preferences.get(FILTER_CONTENT_TYPE).next(ContentType.entries))
            AssetFeedAction.ToggleFavoritesOnly ->
                preferences.save(ALL_ASSETS_SHOW_FAVORITES_ONLY, !preferences.get(ALL_ASSETS_SHOW_FAVORITES_ONLY))
            AssetFeedAction.Reshuffle, AssetFeedAction.Refresh -> activePrefs?.let(::loadFromStart)
            AssetFeedAction.LoadMore -> loadNextPage()
        }
    }

    fun currentAssets(): List<Asset> = loadState.value.assets

    suspend fun loadMoreAssetsForSlider(): Pair<List<Asset>, Boolean> {
        // A grid prefetch may be in flight; let it land before both read currentPage, otherwise the
        // slideshow requests the same page again and one page is skipped.
        loadJob?.join()
        return pageLoadMutex.withLock {
            val prefs = activePrefs
            if (prefs == null || !loadState.value.hasMore) {
                return@withLock emptyList<Asset>() to false
            }
            loadState.value = loadState.value.copy(isLoadingMore = true)
            fetchPage(prefs, currentPage + 1).fold(
                ifLeft = {
                    loadState.value = loadState.value.copy(isLoadingMore = false, hasMore = false)
                    emptyList<Asset>() to false
                },
                ifRight = { (incoming, hasMore) ->
                    currentPage += 1
                    val added = appendAssets(incoming, hasMore)
                    added to (added.isNotEmpty() && hasMore)
                },
            )
        }
    }

    private fun nextSort(): PhotosOrder? {
        if (!source.supportsSort) return null
        val current = preferences.get(ALL_ASSETS_SORTING)
        return if (current == PhotosOrder.OLDEST_NEWEST) PhotosOrder.NEWEST_OLDEST else PhotosOrder.OLDEST_NEWEST
    }

    private fun loadFromStart(prefs: FeedPrefs) {
        loadJob?.cancel()
        activePrefs = prefs
        currentPage = 1
        loadState.value = loadState.value.copy(
            // The previous grid stays mounted while the new query loads: replacing it with the
            // loading state would drop D-pad focus off the chip that triggered the reload.
            hasMore = false,
            isLoading = true,
            isLoadingMore = false,
            errorMessage = null,
        )
        loadJob = scope.launch {
            fetchPage(prefs, page = 1).fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(
                        assets = emptyList(),
                        isLoading = false,
                        errorMessage = error,
                    )
                },
                ifRight = { (assets, hasMore) ->
                    loadState.value = FeedLoadState(
                        assets = assets.distinctBy { it.id },
                        hasMore = hasMore,
                        isLoading = false,
                    )
                },
            )
        }
    }

    private fun loadNextPage() {
        loadJob = scope.launch {
            pageLoadMutex.withLock { fetchNextPage() }
        }
    }

    private suspend fun fetchNextPage() {
        val prefs = activePrefs ?: return
        val current = loadState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return
        loadState.value = current.copy(isLoadingMore = true)
        fetchPage(prefs, currentPage + 1).fold(
            ifLeft = {
                // The grid restarts its prefetch as soon as it sees hasMore with no load running,
                // so a failed page must stop paging instead of retrying the same page forever.
                loadState.value = loadState.value.copy(isLoadingMore = false, hasMore = false)
            },
            ifRight = { (incoming, hasMore) ->
                currentPage += 1
                appendAssets(incoming, hasMore)
            },
        )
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

    private suspend fun fetchPage(prefs: FeedPrefs, page: Int): Either<String, Pair<List<Asset>, Boolean>> =
        // An empty message makes the screen fall back to its translated generic error title; the
        // controller has no Context to resolve strings itself.
        repository.loadFeed(
            AssetFeedQuery(
                source = source,
                page = page,
                pageCount = PAGE_SIZE,
                order = prefs.sortOrder,
                contentType = prefs.contentType,
                favoritesOnly = prefs.favoritesOnly,
                monthsBack = prefs.monthsBack,
                yearsBack = prefs.yearsBack,
                periodDays = prefs.periodDays,
            ),
        ).map { it.assets to it.hasMore }
}

private fun <T> T.next(entries: List<T>): T = entries[(entries.indexOf(this) + 1) % entries.size]

private fun buildUiState(
    source: AssetFeedSource,
    state: FeedLoadState,
    prefs: FeedPrefs,
    hostName: String,
): AssetFeedUiState = AssetFeedUiState(
    source = source,
    dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = source.groupsByDay,
        thumbnailUrlFor = { asset ->
            ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, prefs.loadEdited)
        },
    ),
    hasMore = state.hasMore,
    isLoading = state.isLoading,
    isLoadingMore = state.isLoadingMore,
    errorMessage = state.errorMessage,
    sortOrder = prefs.sortOrder,
    contentType = prefs.contentType,
    favoritesOnly = prefs.favoritesOnly,
    monthsBack = prefs.monthsBack,
    yearsBack = prefs.yearsBack,
    periodDays = prefs.periodDays,
)
