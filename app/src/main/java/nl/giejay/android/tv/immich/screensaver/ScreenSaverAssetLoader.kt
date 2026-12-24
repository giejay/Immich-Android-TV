package nl.giejay.android.tv.immich.screensaver

import androidx.annotation.StringRes
import arrow.core.Either
import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
) {
    interface Host {
        /** Host resolves [messageRes] against its own Context and shows a toast. */
        fun showScreenSaverMessage(@StringRes messageRes: Int, longDuration: Boolean = false)

        /** DreamService.finish() for the dream, NavController.popBackStack() for the preview. */
        fun exitScreenSaver()

        /** Host calls loadMediaSliderView(configuration) and starts the slideshow. */
        fun onScreenSaverConfigurationReady(configuration: MediaSliderConfiguration)

        /**
         * True for the preview: leave the screen instead of sitting on black when there is
         * nothing to show. The real dream keeps its existing stay-on-black behaviour.
         */
        val exitWhenNothingToShow: Boolean
            get() = false
    }

    fun start(): Job = scope.launch(Dispatchers.IO) {
        val excludedAssetIds = loadExcludedAssetIds()
        val excludeFilter: (List<Asset>) -> List<Asset> = { assets ->
            filterExcludedAssets(assets, excludedAssetIds)
        }

        when (val screenSaverType = PreferenceManager.get(SCREENSAVER_TYPE)) {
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

    private suspend fun loadExcludedAssetIds(): Set<String> {
        val excludedAlbums = PreferenceManager.get(EXCLUDE_ASSETS_IN_ALBUM)
        // Skip the album-assets API round-trip when no exclusion albums are configured.
        if (excludedAlbums.isEmpty()) return emptySet()

        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        return apiClient.listAssetsFromAlbum(
            albumIds = excludedAlbums.toList(),
            pageCount = MAX_SEARCH_PAGE_SIZE,
            isFavorite = isFavorite,
        )
            .getOrElseLogged("excluded albums $excludedAlbums", AssetResponse(emptyList(), false))
            .assets
            .map { it.id }
            .toSet()
    }

    private suspend fun loadPagedAssets(
        screenSaverType: ScreenSaverType,
        excludeFilter: (List<Asset>) -> List<Asset>,
    ) {
        val filteredLoader = FilteredAssetLoader(filterAssets = excludeFilter)
        val nextPage = AtomicInteger(0)
        val fetchNextPage: suspend () -> Either<String, AssetResponse> = {
            fetchPagedAssets(screenSaverType, page = nextPage.getAndIncrement()).map(::mixedForPortraitPairs)
        }

        filteredLoader.load(fetchNextPage).fold(
            ifLeft = { error ->
                Timber.w("Failed to load assets for screensaver type %s: %s", screenSaverType, error)
                // Only the in-app preview leaves on failure; the Android DreamService stays running.
                if (host.exitWhenNothingToShow) {
                    failAndExit(R.string.could_not_load_assets)
                }
            },
            ifRight = { response ->
                // Omit loadMore once the server reports there are no further pages to fetch.
                val loadMore = if (response.canLoadMore) {
                    toSliderLoadMore { filteredLoader.load(fetchNextPage) }
                } else {
                    null
                }
                setInitialAssets(response.assets, loadMore)
            },
        )
    }

    /**
     * Recent and similar photos arrive sorted by date. With portraits merged they play mixed, as
     * pairs are made from the whole page; album photos must keep the order their source gives them.
     */
    private fun mixedForPortraitPairs(page: AssetResponse): AssetResponse =
        if (PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)) page.copy(assets = page.assets.shuffled()) else page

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
    ) {
        if (albums.isEmpty()) {
            failAndExit(R.string.set_albums_screensaver_error)
            return
        }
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
        source.nextBatch().fold(
            ifLeft = { error ->
                Timber.w("Failed to load screensaver album assets: %s", error)
                failAndExit(R.string.could_not_load_assets)
            },
            ifRight = { initial ->
                val loadMore = if (initial.canLoadMore) toSliderLoadMore(source::nextBatch) else null
                setInitialAssets(initial.assets, loadMore)
            },
        )
    }

    private suspend fun loadImagesFromPeople(
        people: List<String>,
        excludeFilter: (List<Asset>) -> List<Asset>,
    ) {
        if (people.isEmpty()) {
            // No people configured at all: show the dedicated configuration prompt.
            failAndExit(R.string.set_people_screensaver_error)
            return
        }
        val personUuids = people.mapNotNull { id ->
            runCatching { UUID.fromString(id) }.onFailure {
                Timber.w(it, "Ignoring invalid person UUID in screensaver preferences: %s", id)
            }.getOrNull()
        }
        if (personUuids.isEmpty()) {
            // Stored IDs existed but none parsed as valid UUIDs; exit with a generic load error.
            failAndExit(R.string.could_not_load_assets)
            return
        }

        val filteredLoader = FilteredAssetLoader(filterAssets = excludeFilter)
        val seenAssetIds = HashSet<String>()
        val response = filteredLoader.load(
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
        ).getOrElse { AssetResponse(emptyList(), false) }

        val loadMore = if (response.canLoadMore) {
            toSliderLoadMore {
                filteredLoader.load(
                    fetch = {
                        loadNextAssetsFromPeople(personUuids, random = false, seenAssetIds = seenAssetIds)
                    },
                )
            }
        } else {
            null
        }
        setInitialAssets(response.assets.shuffled(), loadMore)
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

    private suspend fun failAndExit(@StringRes messageRes: Int) = withContext(Dispatchers.Main) {
        host.showScreenSaverMessage(messageRes)
        host.exitScreenSaver()
    }

    private suspend fun setInitialAssets(
        assets: List<Asset>,
        loadMore: LoadMore?,
    ) = withContext(Dispatchers.Main) {
        if (assets.isEmpty()) {
            host.showScreenSaverMessage(R.string.no_assets_for_screensaver, longDuration = true)
            // Keep the system DreamService alive on black screen, whereas the preview returns back.
            if (host.exitWhenNothingToShow) {
                host.exitScreenSaver()
            }
        } else {
            // Only initialize MediaSliderView once at least one asset is ready to display.
            host.onScreenSaverConfigurationReady(
                buildScreenSaverConfiguration(assets, loadMore, scope, favoriteService),
            )
        }
    }

    companion object {
        private const val PAGE_COUNT = 100
        private const val TARGET_RANDOM_BATCH_SIZE = 50
    }
}
