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
        PreferenceManager.get(DEBUG_MODE)
    )

/**
 * THE single construction site of the screensaver MediaSliderConfiguration. Having exactly one
 * literal is what guarantees the in-app preview and the real DreamService stay identical.
 */
internal fun buildScreenSaverConfiguration(
    assets: List<Asset>,
    loadMore: LoadMore?,
    scope: CoroutineScope,
    favoriteService: FavoriteService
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
    private val favoriteService: FavoriteService = FavoriteService()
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

    private var currentPage = 0
    private var excludedAssetIds: Set<String> = emptySet()
    private val filteredAssetLoader = FilteredAssetLoader(
        filterAssets = { filterExcludedAssets(it, excludedAssetIds) }
    )
    private val loadedAssetIds = mutableSetOf<String>()

    fun start(): Job = scope.launch(Dispatchers.IO) {
        val excludedAlbums = PreferenceManager.get(EXCLUDE_ASSETS_IN_ALBUM)
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        if (excludedAlbums.isNotEmpty()) {
            excludedAssetIds = apiClient.listAssetsFromAlbum(excludedAlbums.toList(), pageCount = MAX_SEARCH_PAGE_SIZE, isFavorite = isFavorite)
                .getOrElseLogged("excluded albums $excludedAlbums", AssetResponse(emptyList(), false))
                .assets
                .map { it.id }
                .toSet()
        }

        if (ScreenSaverType.ALBUMS == PreferenceManager.get(SCREENSAVER_TYPE)) {
            loadImagesFromAlbums(PreferenceManager.get(SCREENSAVER_ALBUMS).toList())
        }
        else if (ScreenSaverType.PEOPLE == PreferenceManager.get(SCREENSAVER_TYPE)) {
            loadImagesFromPeople(PreferenceManager.get(SCREENSAVER_PEOPLE).toList())
        }
        else {
            val screenSaverType = PreferenceManager.get(SCREENSAVER_TYPE)
            filteredAssetLoader.load({ loadNextAssets(screenSaverType) }).fold(
                ifLeft = { error ->
                    Timber.w("Failed to load assets for screensaver type %s: %s", screenSaverType, error)
                    if (host.exitWhenNothingToShow) {
                        failAndExit(R.string.could_not_load_assets)
                    }
                },
                ifRight = { response ->
                    setInitialAssets(
                        response.assets,
                        if (response.canLoadMore) createLoadMore { loadNextAssets(screenSaverType) } else null
                    )
                }
            )
        }
    }

    private suspend fun loadNextAssets(screenSaverType: ScreenSaverType): Either<String, AssetResponse> {
        val contentType = if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        val page = currentPage
        currentPage += 1
        return when (screenSaverType) {
            ScreenSaverType.RECENT -> apiClient.recentAssets(
                page,
                PAGE_COUNT,
                contentType = contentType,
                isFavorite = isFavorite,
                monthsBack = PreferenceManager.get(RECENT_ASSETS_MONTHS_BACK),
            )
            ScreenSaverType.SIMILAR_TIME_PERIOD -> apiClient.similarAssets(
                page,
                PAGE_COUNT,
                contentType = contentType,
                isFavorite = isFavorite,
                yearsBack = PreferenceManager.get(SIMILAR_ASSETS_YEARS_BACK),
                periodDays = PreferenceManager.get(SIMILAR_ASSETS_PERIOD_DAYS),
            )
            else -> apiClient.listAssets(page, PAGE_COUNT, true, contentType = contentType, isFavorite = isFavorite)
        }
    }

    private fun createLoadMore(fetch: suspend () -> Either<String, AssetResponse>): LoadMore = suspend {
        filteredAssetLoader.load(fetch).fold(
            { error ->
                Timber.w("Failed to load more screensaver assets: %s", error)
                LoadMoreResult(emptyList(), false)
            },
            { response ->
                LoadMoreResult(
                    response.assets.toSliderItems(false, PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)),
                    response.canLoadMore
                )
            }
        )
    }

    private suspend fun loadImagesFromAlbums(albums: List<String>) {
        if (albums.isEmpty()) {
            failAndExit(R.string.set_albums_screensaver_error)
            return
        }
        val contentType =
            if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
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
            filterAssets = { filterExcludedAssets(it, excludedAssetIds) },
        )
        source.nextBatch().fold(
            ifLeft = { error ->
                Timber.w("Failed to load screensaver album assets: %s", error)
                failAndExit(R.string.could_not_load_assets)
            },
            ifRight = { initial ->
                setInitialAssets(
                    initial.assets,
                    if (initial.canLoadMore) createDirectLoadMore { source.nextBatch() } else null,
                )
            },
        )
    }

    private fun createDirectLoadMore(fetch: suspend () -> Either<String, AssetResponse>): LoadMore = suspend {
        fetch().fold(
            { error ->
                Timber.w("Failed to load more screensaver assets: %s", error)
                LoadMoreResult(emptyList(), false)
            },
            { response ->
                LoadMoreResult(
                    response.assets.toSliderItems(false, PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)),
                    response.canLoadMore,
                )
            },
        )
    }

    private suspend fun loadImagesFromPeople(people: List<String>) {
        if (people.isEmpty()) {
            failAndExit(R.string.set_people_screensaver_error)
            return
        }
        val personUuids = people.mapNotNull { id ->
            runCatching { UUID.fromString(id) }.onFailure {
                Timber.w(it, "Ignoring invalid person UUID in screensaver preferences: %s", id)
            }.getOrNull()
        }
        if (personUuids.isEmpty()) {
            failAndExit(R.string.could_not_load_assets)
            return
        }
        val response = filteredAssetLoader.load(
            fetch = {
                loadNextAssetsFromPeople(personUuids, random = true).fold(
                    {
                        Timber.w("Could not load random assets for people, falling back to search")
                        loadNextAssetsFromPeople(personUuids, random = false)
                    },
                    { Either.Right(it) },
                )
            },
            retry = {
                Timber.w("Random asset search for people was empty, using regular search endpoint")
                loadNextAssetsFromPeople(personUuids, random = false)
            },
        ).getOrElse { AssetResponse(emptyList(), false) }

        setInitialAssets(
            response.assets.shuffled(),
            if (response.canLoadMore) {
                createLoadMore { loadNextAssetsFromPeople(personUuids, random = false) }
            } else {
                null
            },
        )
    }

    private suspend fun loadNextAssetsFromPeople(
        people: List<UUID>,
        random: Boolean = false,
    ): Either<String, AssetResponse> {
        val contentType =
            if (PreferenceManager.get(SCREENSAVER_INCLUDE_VIDEOS)) ContentType.ALL else ContentType.IMAGE
        val isFavorite = PreferenceManager.get(SCREENSAVER_SHOW_FAVORITES_ONLY)
        val response = if (random) {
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
            apiClient.listAssets(
                page = 1,
                pageCount = MAX_SEARCH_PAGE_SIZE,
                random = false,
                contentType = contentType,
                personIds = people,
                isFavorite = isFavorite,
            ).map { AssetResponse(it.assets.shuffled(), it.canLoadMore) }
        }
        return response.map { it.copy(assets = it.assets.filter { asset -> loadedAssetIds.add(asset.id) }) }
    }

    private suspend fun failAndExit(@StringRes messageRes: Int) = withContext(Dispatchers.Main) {
        host.showScreenSaverMessage(messageRes)
        host.exitScreenSaver()
    }

    private suspend fun setInitialAssets(assets: List<Asset>, loadMore: (suspend () -> LoadMoreResult)?) = withContext(Dispatchers.Main) {
        if (assets.isEmpty()) {
            host.showScreenSaverMessage(R.string.no_assets_for_screensaver, longDuration = true)
            if (host.exitWhenNothingToShow) {
                host.exitScreenSaver()
            }
        } else {
            host.onScreenSaverConfigurationReady(
                buildScreenSaverConfiguration(assets, loadMore, scope, favoriteService)
            )
        }
    }

    companion object {
        private const val PAGE_COUNT = 100
        private const val TARGET_RANDOM_BATCH_SIZE = 50
    }
}
