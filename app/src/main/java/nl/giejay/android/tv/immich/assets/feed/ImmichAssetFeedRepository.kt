package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import arrow.core.getOrElse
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

    private var cachedAlbumIds: Set<String>? = null
    private var cachedExcludedAssetIds: Set<String> = emptySet()

    override suspend fun loadFeed(query: AssetFeedQuery): Either<String, AssetFeedPage> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        val client = apiClientProvider.get()
        val excluded = excludedAssetIds(client, preferences.get(EXCLUDE_ASSETS_IN_ALBUM))
        return loadRawPage(client, query).map { raw ->
            AssetFeedPage(
                // Both filters run client-side, so "more" must be decided on the raw page size.
                assets = raw.assets.filterNot { it.id in excluded }.filterNotExcludedByTag(),
                hasMore = if (query.source.isRandomBacked) {
                    raw.assets.size >= query.pageCount
                } else {
                    raw.canLoadMore
                },
            )
        }
    }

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
     * Union of the assets inside the excluded albums, cached per album-id set. It is fetched with
     * `isFavorite = false` so toggling the favorites chip reuses the cache instead of refetching.
     */
    private suspend fun excludedAssetIds(client: ApiClient, albumIds: Set<String>): Set<String> {
        if (cachedAlbumIds == albumIds) return cachedExcludedAssetIds
        cachedExcludedAssetIds = albumIds.map { albumId ->
            client.listAssetsFromAlbum(listOf(albumId), pageCount = MAX_SEARCH_PAGE_SIZE, isFavorite = false)
                .getOrElse { AssetResponse(emptyList(), false) }
                .assets
                .map(Asset::id)
        }.flatten().toSet()
        cachedAlbumIds = albumIds
        return cachedExcludedAssetIds
    }
}

private fun List<Asset>.filterNotExcludedByTag(): List<Asset> =
    filter { asset -> asset.tags?.none { it.name == EXCLUDED_TAG_NAME } ?: true }
