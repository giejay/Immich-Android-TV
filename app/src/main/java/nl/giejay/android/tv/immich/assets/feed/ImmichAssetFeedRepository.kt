package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetResponse
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val EXCLUDED_TAG_NAME = "exclude_immich_tv"

@Singleton
class ImmichAssetFeedRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : AssetFeedRepository {

    /** The server and album set that [cachedExcludedAssetIds] belongs to. */
    private data class ExcludedAlbumKey(val hostName: String, val albumIds: Set<String>)

    private val cacheMutex = Mutex()
    private var cachedKey: ExcludedAlbumKey? = null
    private var cachedExcludedAssetIds: Set<String> = emptySet()

    override suspend fun loadFeed(query: AssetFeedQuery): Either<String, AssetFeedPage> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        val client = apiClientProvider.get()
        val excludedKey = ExcludedAlbumKey(preferences.hostName, preferences.get(EXCLUDE_ASSETS_IN_ALBUM))
        // An exclusion set we could not read would show assets the user asked to hide, so a failed
        // lookup fails the feed instead of filtering with an empty set.
        return excludedAssetIds(client, excludedKey).fold(
            ifLeft = { Either.Left(it) },
            ifRight = { excluded -> loadRawPage(client, query).map { raw -> page(excluded, query, raw) } },
        )
    }

    private fun page(excluded: Set<String>, query: AssetFeedQuery, raw: AssetResponse): AssetFeedPage =
        AssetFeedPage(
            // Both filters run client-side, so "more" must be decided on the raw page size.
            assets = raw.assets.filterNot { it.id in excluded }.filterNotExcludedByTag(),
            hasMore = if (query.source.isRandomBacked) {
                raw.assets.size >= query.pageCount
            } else {
                raw.canLoadMore
            },
        )

    private suspend fun loadRawPage(client: ApiClient, query: AssetFeedQuery): Either<String, AssetResponse> =
        when (query.source) {
            AssetFeedSource.PHOTOS -> client.listAssets(
                page = query.page,
                pageCount = query.pageCount,
                random = false,
                order = if (query.order == PhotosOrder.NEWEST_OLDEST) "desc" else "asc",
                contentType = query.contentType,
                isFavorite = query.favoritesOnly,
            )
            AssetFeedSource.RANDOM -> client.listAssets(
                page = query.page,
                pageCount = query.pageCount,
                random = true,
                contentType = query.contentType,
                isFavorite = query.favoritesOnly,
            )
            AssetFeedSource.RECENT -> client.recentAssets(
                page = query.page,
                pageCount = query.pageCount,
                contentType = query.contentType,
                isFavorite = query.favoritesOnly,
                monthsBack = query.monthsBack,
            )
            AssetFeedSource.SEASONAL -> client.similarAssets(
                page = query.page,
                pageCount = query.pageCount,
                contentType = query.contentType,
                isFavorite = query.favoritesOnly,
                yearsBack = query.yearsBack,
                periodDays = query.periodDays,
            )
        }

    /**
     * Union of the assets inside the excluded albums, cached per server and album-id set. It is
     * fetched with `isFavorite = false` so toggling the favorites chip reuses the cache instead of
     * refetching. A failed lookup is not cached, so the next load retries it instead of caching an
     * empty set that would silently show the excluded albums' assets.
     */
    private suspend fun excludedAssetIds(client: ApiClient, key: ExcludedAlbumKey): Either<String, Set<String>> {
        if (key.albumIds.isEmpty()) return Either.Right(emptySet())
        return cacheMutex.withLock {
            if (cachedKey == key) return@withLock Either.Right(cachedExcludedAssetIds)
            val excluded = mutableSetOf<String>()
            for (albumId in key.albumIds) {
                val page = client.listAssetsFromAlbum(
                    albumIds = listOf(albumId),
                    pageCount = MAX_SEARCH_PAGE_SIZE,
                    isFavorite = false,
                )
                val assets = page.fold(
                    ifLeft = { return@withLock Either.Left(it) },
                    ifRight = { response -> response.assets },
                )
                excluded += assets.map(Asset::id)
            }
            cachedKey = key
            cachedExcludedAssetIds = excluded
            Either.Right(excluded)
        }
    }
}

private fun List<Asset>.filterNotExcludedByTag(): List<Asset> =
    filter { asset -> asset.tags?.none { it.name == EXCLUDED_TAG_NAME } ?: true }
