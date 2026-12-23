package nl.giejay.android.tv.immich.album

import arrow.core.Either
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.MAX_SEARCH_PAGE_SIZE
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val EXCLUDED_TAG_NAME = "exclude_immich_tv"

@Singleton
class ImmichAlbumRepository @Inject constructor(
    private val apiClientProvider: Provider<ApiClient>,
    private val preferences: AppPreferences,
) : AlbumRepository {

    override suspend fun loadAlbums(): Either<String, List<Album>> = withClient { it.listAlbums() }

    override suspend fun loadAlbum(albumId: String): Either<String, Album> =
        withClient { it.getAlbum(albumId) }

    override suspend fun loadAlbumAssets(
        albumId: String,
        albumName: String,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, AlbumAssetPage> = withClient { client ->
        client.listAssets(
            page = page,
            pageCount = pageCount,
            order = if (order == PhotosOrder.NEWEST_OLDEST) "desc" else "asc",
            contentType = contentType,
            albumIds = listOf(albumId),
            isFavorite = favoritesOnly,
        ).map { response ->
            val filtered = response.assets.filterVisible(contentType, albumName)
            AlbumAssetPage(assets = filtered, hasMore = response.assets.size >= pageCount)
        }
    }

    override suspend fun loadRandomAlbumAssets(
        albumId: String,
        albumName: String,
        pageCount: Int,
        contentType: ContentType,
    ): Either<String, List<Asset>> = withClient { client ->
        client.listAssets(
            page = 1,
            pageCount = pageCount,
            random = true,
            contentType = contentType,
            albumIds = listOf(albumId),
        ).map { response ->
            response.assets.filterVisible(contentType, albumName)
        }
    }

    override suspend fun loadAllAlbumAssets(
        albumId: String,
        albumName: String,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, List<Asset>> = withClient { client ->
        client.listAssetsFromAlbum(
            albumIds = listOf(albumId),
            contentType = contentType,
            pageCount = MAX_SEARCH_PAGE_SIZE,
            isFavorite = favoritesOnly,
        ).map { response ->
            response.assets.filterVisible(contentType, albumName)
        }
    }

    override suspend fun loadAlbumMonths(
        albumId: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimeBucketSummary>> = withClient { it.getAlbumTimelineBuckets(albumId, favoritesOnly) }

    override suspend fun loadAlbumMonth(
        albumId: String,
        month: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimelineAsset>> = withClient { it.getAlbumTimelineBucket(albumId, month, favoritesOnly) }

    private suspend inline fun <T> withClient(block: (ApiClient) -> Either<String, T>): Either<String, T> {
        if (!preferences.isLoggedIn()) return Either.Left("Not signed in")
        return block(apiClientProvider.get())
    }
}

private fun List<Asset>.filterVisible(contentType: ContentType, albumName: String): List<Asset> =
    filter { contentType == ContentType.ALL || it.type.equals(contentType.name, ignoreCase = true) }
        .filter { asset -> asset.tags?.none { it.name == EXCLUDED_TAG_NAME } ?: true }
        .map { it.copy(albumName = albumName) }
