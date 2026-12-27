package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import kotlinx.coroutines.CancellationException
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
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.PHOTO_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO

private const val STOP_TIMEOUT_MS = 5000L
private const val PAGE_SIZE = 100
private const val THUMBNAIL_FORMAT = "thumbnail"

private data class FeedLoadState(
    val assets: List<Asset> = emptyList(),
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

/** One page may be in flight at a time, and only while the last page reported more. */
private val FeedLoadState.isReadyForNextPage: Boolean
    get() = !isLoading && !isLoadingMore && hasMore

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

    /** The page-one load for the active query; a reset cancels it. */
    private var loadJob: Job? = null

    /**
     * The next-page load, kept apart from [loadJob]: a reset must cancel the page it is looking for
     * instead of only the job that happened to be launched last.
     */
    private var nextPageJob: Job? = null

    /** Bumped on every reset; a page fetched for an older query is dropped instead of appended. */
    private var generation = 0

    /** Serialises paging so the grid prefetch and the slideshow never fetch the same page twice. */
    private val pageLoadMutex = Mutex()

    private val feedPrefsFlow = preferences.observeFeedPrefs(source)

    val uiState: StateFlow<AssetFeedUiState> = combine(
        loadState,
        feedPrefsFlow,
        // These only change how the photos look: a change must repaint the grid, never refetch it.
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
        preferences.observe(PHOTO_LAYOUT),
    ) { state, prefs, loadEdited, photoLayout ->
        buildUiState(source, state, prefs, preferences.hostName, loadEdited).copy(photoLayout = photoLayout)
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

    /**
     * The slideshow's own paging; shares the page counter and mutex with the grid. Callers run on
     * the controller's dispatcher (see [AssetFeedsViewModel.loadMoreAssetsForSlider]).
     */
    suspend fun loadMoreAssetsForSlider(): Pair<List<Asset>, Boolean> =
        pageLoadMutex.withLock { loadNextPageLocked() }

    private fun nextSort(): PhotosOrder? {
        if (!source.supportsSort) return null
        val current = preferences.get(ALL_ASSETS_SORTING)
        return if (current == PhotosOrder.OLDEST_NEWEST) PhotosOrder.NEWEST_OLDEST else PhotosOrder.OLDEST_NEWEST
    }

    private fun loadFromStart(prefs: FeedPrefs) {
        val requestedFor = ++generation
        loadJob?.cancel()
        nextPageJob?.cancel()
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
            val result = fetchPage(prefs, page = 1)
            if (requestedFor != generation) return@launch
            result.fold(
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
        if (nextPageJob?.isActive == true) return
        nextPageJob = scope.launch { pageLoadMutex.withLock { loadNextPageLocked() } }
    }

    /**
     * Fetches and appends the page after [currentPage]. Callers hold [pageLoadMutex], so a reset
     * cannot move the counter between reading it and appending the page.
     */
    private suspend fun loadNextPageLocked(): Pair<List<Asset>, Boolean> {
        val prefs = activePrefs
        val current = loadState.value
        if (prefs == null || !current.isReadyForNextPage) {
            return emptyList<Asset>() to false
        }
        val requestedFor = generation
        val page = currentPage + 1
        loadState.value = current.copy(isLoadingMore = true)
        val fetched = try {
            fetchPage(prefs, page)
        } catch (cancelled: CancellationException) {
            // Leaving the slideshow cancels the page it asked for. The flag has to be cleared here:
            // nobody else does it, and a stuck "loading more" stops the grid from paging at all.
            if (requestedFor == generation) {
                loadState.value = loadState.value.copy(isLoadingMore = false)
            }
            throw cancelled
        }
        return fetched.fold(
            ifLeft = {
                // The grid restarts its prefetch as soon as it sees hasMore with no load running,
                // so a failed page must stop paging instead of retrying the same page forever.
                if (requestedFor == generation) {
                    loadState.value = loadState.value.copy(isLoadingMore = false, hasMore = false)
                }
                emptyList<Asset>() to false
            },
            ifRight = { (incoming, hasMore) ->
                if (requestedFor != generation) {
                    // The query was replaced while this page was in flight: its assets belong to the
                    // old feed and appending them would also move the counter past page one.
                    emptyList<Asset>() to false
                } else {
                    currentPage = page
                    val added = appendAssets(incoming, hasMore)
                    added to (added.isNotEmpty() && hasMore)
                }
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
    loadEdited: Boolean,
): AssetFeedUiState = AssetFeedUiState(
    source = source,
    dayGroups = AlbumDayGrouper.group(
        assets = state.assets,
        groupByDay = source.groupsByDay,
        thumbnailUrlFor = { asset ->
            ApiUtil.getThumbnailUrl(hostName, asset.id, THUMBNAIL_FORMAT, loadEdited)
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
