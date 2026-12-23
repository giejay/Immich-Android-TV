package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.Immutable

/**
 * How many items the album holds under the active filters, as far as that is known. From most to
 * least precise: "40 photos · 20 videos", "60 items" and "50+ items".
 */
@Immutable
sealed interface AlbumItemCount {

    /** Items in the whole album, or null while only a lower bound is known. */
    val total: Int?

    /** Every item is known, so photos and videos are counted separately. */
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
