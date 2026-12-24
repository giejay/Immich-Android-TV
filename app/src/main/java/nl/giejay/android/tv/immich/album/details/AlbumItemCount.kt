package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.api.model.Asset

private const val VIDEO_TYPE = "VIDEO"

/**
 * How many items the album holds under the active filters, as far as that is known. From most to
 * least precise: "40 photos · 20 videos", "60 items" and "50+ items".
 */
@Immutable
sealed interface AlbumItemCount {

    /** Items in the whole album, or null while only a lower bound is known. */
    val total: Int?

    /** Every item is loaded, so photos and videos are counted separately. */
    data class PhotosAndVideos(val photos: Int, val videos: Int) : AlbumItemCount {
        override val total: Int get() = photos + videos
    }

    /** The total is known, but not how many of the items are videos. */
    data class Items(override val total: Int) : AlbumItemCount

    /** Only the loaded items are known, and the server has more. */
    data class AtLeast(val loaded: Int) : AlbumItemCount {
        override val total: Int? get() = null
    }
}

/**
 * Counts an album of which only the first pages may be loaded.
 *
 * @param albumTotal what the server says the whole album holds; null when unknown or when a filter
 * is active, because the server's total ignores filters
 */
internal fun countAlbumItems(loadedAssets: List<Asset>, hasMorePages: Boolean, albumTotal: Int?): AlbumItemCount =
    when {
        // The loaded items go first: the server's total includes items the app leaves out.
        !hasMorePages -> {
            val videos = loadedAssets.count { it.type.equals(VIDEO_TYPE, ignoreCase = true) }
            AlbumItemCount.PhotosAndVideos(photos = loadedAssets.size - videos, videos = videos)
        }
        albumTotal != null -> AlbumItemCount.Items(maxOf(albumTotal, loadedAssets.size))
        else -> AlbumItemCount.AtLeast(loadedAssets.size)
    }
