package nl.giejay.android.tv.immich.screensaver

import androidx.annotation.StringRes
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.ApiClientConfig
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.DEBUG_MODE
import nl.giejay.android.tv.immich.shared.prefs.DISABLE_SSL_VERIFICATION
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INCLUDE_VIDEOS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_YEARS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.util.Utils.pmap
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.slider.FavoriteService
import nl.giejay.android.tv.immich.slider.buildScreensaverSliderConfig
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.util.LoadMore
import nl.giejay.mediaslider.util.LoadMoreResult
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

// internal so app/src/test can call it directly without instantiating ScreenSaverService
internal fun <T> Either<String, T>.getOrElseLogged(logContext: String, default: T): T =
    this.onLeft { error -> Timber.w("Failed to load assets for %s: %s", logContext, error) }
        .getOrElse { default }

internal fun filterExcludedAssets(assets: List<Asset>, excludedAssetIds: Set<String>): List<Asset> =
    assets.filter { asset -> asset.tags?.none { it.name == "exclude_immich_tv" } ?: true }
        .filterNot { excludedAssetIds.contains(it.id) }

/** Single construction site of the screensaver's ApiClientConfig, shared by both hosts. */
internal fun screenSaverApiClientConfig(): ApiClientConfig =
    ApiClientConfig(
        PreferenceManager.hostName,
        PreferenceManager.get(API_KEY),
        PreferenceManager.get(DISABLE_SSL_VERIFICATION),
        PreferenceManager.get(DEBUG_MODE),
    )

/**
 * THE single construction site of the screensaver MediaSliderConfiguration. Having exactly one
 * literal is what guarantees the in-app preview and the real DreamService stay identical.
 */
internal fun buildScreenSaverConfiguration(
    assets: List<Asset>,
    loadMore: LoadMore?,
    scope: CoroutineScope,
    favoriteService: FavoriteService,
): MediaSliderConfiguration = buildScreensaverSliderConfig(
    assets = assets,
    loadMore = loadMore,
    scope = scope,
    favoriteService = favoriteService,
)

/**
 * Loads the assets for the Immich screensaver and builds its MediaSliderConfiguration.
 *
 * Context-agnostic on purpose: the host owns the view and all UI side effects, so the exact same
 * loading pipeline backs both [ScreenSaverService] and the in-app [ScreenSaverPreviewFragment].
 * Every [Host] callback is invoked on the main thread.
 */
class ScreenSaverAssetLoader(
    private val scope: CoroutineScope,
    private val apiClient: ApiClient,
    private val host: Host,
    private val favoriteService: FavoriteService = FavoriteService(),
    private val retryDelayMillis: Long = RETRY_DELAY_MILLIS,
) {
    interface Host {
        /** Host resolves [messageRes] against its own Context and shows a toast. */
        fun showScreenSaverMessage(@StringRes messageRes: Int)

        /** There is nothing to show yet: tell why until [onScreenSaverConfigurationReady] is called. */
        fun showScreenSaverError(@StringRes messageRes: Int)

        /** DreamService.finish() for the dream, NavController.popBackStack() for the preview. */
        fun exitScreenSaver()

        /** Host calls loadMediaSliderView(configuration) and starts the slideshow. */
        fun onScreenSaverConfigurationReady(configuration: MediaSliderConfiguration)
    }

    /** Keeps trying until there is something to show, so a server that comes back is picked up. */
    fun start(): Job = scope.launch(Dispatchers.IO) {
        while (true) {
            when (val result = load()) {
                is LoadResult.Loaded -> if (result.assets.isNotEmpty()) {
                    showAssets(result)
                    return@launch
                } else {
                    showError(R.string.no_assets_for_screensaver)
                }
                is LoadResult.NotConfigured -> {
                    failAndExit(result.messageRes)
                    return@launch
                }
                is LoadResult.Failed -> {
                    Timber.w("Failed to load screensaver assets: %s", result.error)
                    showError(R.string.could_not_load_assets)
                }
            }
            delay(retryDelayMillis)
        }
    }

    private suspend fun load(): LoadResult {
        val excludedAssetIds = apiClient.loadExcludedAssetIds()
        val result = loadWithout(excludedAssetIds.orEmpty())
        // The server came back between the two requests: without this, excluded photos would show.
        // Failing again means an excluded album is gone, which must not stop the screensaver.
        return if (excludedAssetIds == null && result is LoadResult.Loaded) {
            loadWithout(apiClient.loadExcludedAssetIds().orEmpty())
        } else {
            result
        }
    }

    private suspend fun loadWithout(excludedAssetIds: Set<String>): LoadResult {
        val excludeFilter: (List<Asset>) -> List<Asset> = { assets ->
            filterExcludedAssets(assets, excludedAssetIds)
        }

        return when (val screenSaverType = PreferenceManager.get(SCREENSAVER_TYPE)) {
            // Albums and People require per-ID fan-out because Immich AND-filters multi-ID queries.
            ScreenSaverType.ALBUMS -> {
                loadImagesFromAlbums(PreferenceManager.get(SCREENSAVER_ALBUMS).toList(), excludeFilter)
            }
            ScreenSaverType.PEOPLE -> {
                loadImagesFromPeople(PreferenceManager.get(SCREENSAVER_PEOPLE).toList(), excludeFilter)
            }
            // RANDOM, RECENT, and SIMILAR_TIME_PERIOD can be paginated directly from one endpoint.
            else -> {
                loadPagedAssets(screenSaverType, excludeFilter)
            }
        }
    }

    private suspend fun loadPagedAssets(
        screenSaverType: ScreenSaverType,
        excludeFilter: (List<Asset>) -> List<Asset>,
    ): LoadResult {
        val filteredLoader = FilteredAssetLoader(filterAssets = excludeFilter)
        val nextPage = AtomicInteger(0)
        val fetchNextPage: suspend () -> Either<String, AssetResponse> = {
            fetchPagedAssets(screenSaverType, page = nextPage.getAndIncrement()).map(::mixedForPortraitPairs)
        }

        return filteredLoader.load(fetchNextPage).toLoadResult { filteredLoader.load(fetchNextPage) }
    }

    private suspend fun fetchPagedAssets(
        screenSaverType: ScreenSaverType,
        page: Int,
    ): Either<String, AssetResponse> {
        val contentType =
            if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        return when (screenSaverType) {
            ScreenSaverType.RECENT -> apiClient.recentAssets(
                page = page,
                pageCount = PAGE_COUNT,
                contentType = contentType,
                isFavorite = isFavorite,
                monthsBack = PreferenceManager.get(RECENT_ASSETS_MONTHS_BACK),
            )
            ScreenSaverType.SIMILAR_TIME_PERIOD -> apiClient.similarAssets(
                page = page,
                pageCount = PAGE_COUNT,
                contentType = contentType,
                isFavorite = isFavorite,
                yearsBack = PreferenceManager.get(SIMILAR_ASSETS_YEARS_BACK),
                periodDays = PreferenceManager.get(SIMILAR_ASSETS_PERIOD_DAYS),
            )
            // Falls through for ScreenSaverType.RANDOM (library-wide random feed).
            else -> apiClient.listAssets(
                page = page,
                pageCount = PAGE_COUNT,
                random = true,
                contentType = contentType,
                isFavorite = isFavorite,
            )
        }
    }

    private suspend fun loadImagesFromAlbums(
        albums: List<String>,
        excludeFilter: (List<Asset>) -> List<Asset>,
    ): LoadResult {
        if (albums.isEmpty()) return LoadResult.NotConfigured(R.string.set_albums_screensaver_error)
        val contentType =
            if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)

        // ScreensaverAlbumAssetSource filters excluded assets internally as it walks album chunks,
        // so it does not need FilteredAssetLoader's empty-batch backoff delay.
        val source = ScreensaverAlbumAssetSource(
            albumIds = albums,
            fetchRandom = { albumId, pageCount ->
                apiClient.listAssets(
                    page = 1,
                    pageCount = pageCount,
                    random = true,
                    contentType = contentType,
                    albumIds = listOf(albumId),
                    isFavorite = isFavorite,
                )
            },
            fetchAllInAlbum = { albumId ->
                apiClient.listAssetsFromAlbum(
                    albumIds = listOf(albumId),
                    contentType = contentType,
                    pageCount = MAX_SEARCH_PAGE_SIZE,
                    isFavorite = isFavorite,
                )
            },
            filterAssets = excludeFilter,
        )
        return source.nextBatch().toLoadResult(source::nextBatch)
    }

    private suspend fun loadImagesFromPeople(
        people: List<String>,
        excludeFilter: (List<Asset>) -> List<Asset>,
    ): LoadResult {
        val personUuids = people.mapNotNull { id ->
            runCatching { UUID.fromString(id) }.onFailure {
                Timber.w(it, "Ignoring invalid person UUID in screensaver preferences: %s", id)
            }.getOrNull()
        }
        if (personUuids.isEmpty()) {
            // Either no people are chosen yet, or none of the stored IDs is a valid UUID.
            return LoadResult.NotConfigured(
                if (people.isEmpty()) R.string.set_people_screensaver_error else R.string.could_not_load_assets,
            )
        }

        val filteredLoader = FilteredAssetLoader(filterAssets = excludeFilter)
        val seenAssetIds = HashSet<String>()
        return filteredLoader.load(
            fetch = {
                loadNextAssetsFromPeople(personUuids, random = true, seenAssetIds = seenAssetIds).fold(
                    ifLeft = {
                        Timber.w("Could not load random assets for people, falling back to search")
                        loadNextAssetsFromPeople(personUuids, random = false, seenAssetIds = seenAssetIds)
                    },
                    ifRight = { Either.Right(it) },
                )
            },
            retry = {
                Timber.w("Random asset search for people was empty, using regular search endpoint")
                loadNextAssetsFromPeople(personUuids, random = false, seenAssetIds = seenAssetIds)
            },
        ).map { it.copy(assets = it.assets.shuffled()) }.toLoadResult {
            filteredLoader.load(
                fetch = {
                    loadNextAssetsFromPeople(personUuids, random = false, seenAssetIds = seenAssetIds)
                },
            )
        }
    }

    private suspend fun loadNextAssetsFromPeople(
        people: List<UUID>,
        random: Boolean,
        seenAssetIds: MutableSet<String>,
    ): Either<String, AssetResponse> {
        val contentType =
            if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        val response = if (random) {
            // /search/random AND-filters multiple personIds and omits shared photos, so fan out
            // one request per person with at least 1 item each.
            val pageCount = (TARGET_RANDOM_BATCH_SIZE / people.size.coerceAtLeast(1)).coerceAtLeast(1)
            val responses = people.pmap { personId ->
                apiClient.listAssets(
                    page = 1,
                    pageCount = pageCount,
                    random = true,
                    contentType = contentType,
                    personIds = listOf(personId),
                    isFavorite = isFavorite,
                )
            }
            responses.firstOrNull { it.isLeft() }?.let { return it }
            Either.Right(
                AssetResponse(
                    responses.flatMap { it.getOrElse { AssetResponse(emptyList(), true) }.assets }.shuffled(),
                    true,
                ),
            )
        } else {
            // Fallback/loadMore uses deterministic search so shared-only assets are also included.
            apiClient.listAssets(
                page = 1,
                pageCount = MAX_SEARCH_PAGE_SIZE,
                random = false,
                contentType = contentType,
                personIds = people,
                isFavorite = isFavorite,
            ).map { AssetResponse(it.assets.shuffled(), it.canLoadMore) }
        }
        return response.map { page ->
            page.copy(assets = page.assets.filter { asset -> seenAssetIds.add(asset.id) })
        }
    }

    private suspend fun failAndExit(@StringRes messageRes: Int) = withContext(Dispatchers.Main) {
        host.showScreenSaverMessage(messageRes)
        host.exitScreenSaver()
    }

    private suspend fun showError(@StringRes messageRes: Int) = withContext(Dispatchers.Main) {
        host.showScreenSaverError(messageRes)
    }

    private suspend fun showAssets(loaded: LoadResult.Loaded) = withContext(Dispatchers.Main) {
        host.onScreenSaverConfigurationReady(
            buildScreenSaverConfiguration(loaded.assets, loaded.loadMore, scope, favoriteService),
        )
    }

    companion object {
        private const val PAGE_COUNT = 100
        private const val TARGET_RANDOM_BATCH_SIZE = 50
        private const val RETRY_DELAY_MILLIS = 30_000L
    }
}

private sealed interface LoadResult {
    data class Loaded(val assets: List<Asset>, val loadMore: LoadMore?) : LoadResult

    /** The user has to change a setting first, so trying again makes no sense. */
    data class NotConfigured(@StringRes val messageRes: Int) : LoadResult

    data class Failed(val error: String) : LoadResult
}

/** Returns null when the excluded albums could not be loaded. */
private suspend fun ApiClient.loadExcludedAssetIds(): Set<String>? {
    val excludedAlbums = PreferenceManager.get(EXCLUDE_ASSETS_IN_ALBUM)
    // Skip the album-assets API round-trip when no exclusion albums are configured.
    if (excludedAlbums.isEmpty()) return emptySet()

    return listAssetsFromAlbum(
        albumIds = excludedAlbums.toList(),
        pageCount = MAX_SEARCH_PAGE_SIZE,
        isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY),
    )
        .map { response -> response.assets.map { it.id }.toSet() }
        .getOrElseLogged("excluded albums $excludedAlbums", null)
}

/**
 * Recent and similar photos arrive sorted by date. With portraits merged they play mixed, as
 * pairs are made from the whole page; album photos must keep the order their source gives them.
 */
private fun mixedForPortraitPairs(page: AssetResponse): AssetResponse =
    if (PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)) page.copy(assets = page.assets.shuffled()) else page

private fun Either<String, AssetResponse>.toLoadResult(
    fetchNextBatch: suspend () -> Either<String, AssetResponse>,
): LoadResult = fold(
    ifLeft = { LoadResult.Failed(it) },
    ifRight = { response ->
        // Omit loadMore once the server reports there are no further pages to fetch.
        LoadResult.Loaded(response.assets, if (response.canLoadMore) toSliderLoadMore(fetchNextBatch) else null)
    },
)

private fun toSliderLoadMore(
    fetchNextBatch: suspend () -> Either<String, AssetResponse>,
): LoadMore = suspend {
    fetchNextBatch().fold(
        ifLeft = { error ->
            Timber.w("Failed to load more screensaver assets: %s", error)
            LoadMoreResult(emptyList(), false)
        },
        ifRight = { response ->
            val mergePortraits = PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
            LoadMoreResult(
                items = response.assets.toSliderItems(keepOrder = false, mergePortrait = mergePortraits),
                canLoadMore = response.canLoadMore,
            )
        },
    )
}
