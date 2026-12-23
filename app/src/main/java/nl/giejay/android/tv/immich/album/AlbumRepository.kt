package nl.giejay.android.tv.immich.album

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

data class AlbumAssetPage(
    val assets: List<Asset>,
    val hasMore: Boolean,
)

interface AlbumRepository {
    suspend fun loadAlbums(): Either<String, List<Album>>

    suspend fun loadAlbum(albumId: String): Either<String, Album>

    suspend fun loadAlbumAssets(
        albumId: String,
        albumName: String,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, AlbumAssetPage>

    suspend fun loadRandomAlbumAssets(
        albumId: String,
        albumName: String,
        pageCount: Int,
        contentType: ContentType,
    ): Either<String, List<Asset>>

    suspend fun loadAllAlbumAssets(
        albumId: String,
        albumName: String,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, List<Asset>>

    /** The months the album has items in, with the number of items in each. */
    suspend fun loadAlbumMonths(albumId: String, favoritesOnly: Boolean): Either<String, List<TimeBucketSummary>>

    /** Every item of one of the [loadAlbumMonths] months, without EXIF, people or tags. */
    suspend fun loadAlbumMonth(
        albumId: String,
        month: String,
        favoritesOnly: Boolean,
    ): Either<String, List<TimelineAsset>>
}
