package nl.giejay.android.tv.immich.assets.feed

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R

/**
 * A home section that shows a grid of assets and opens the slideshow. Partners and folders have
 * their own screens: they do not share this query shape.
 */
enum class AssetFeedSource(@StringRes val titleRes: Int) {
    PHOTOS(R.string.photos),
    RANDOM(R.string.random),
    RECENT(R.string.recent),
    SEASONAL(R.string.seasonal),
    ;

    /** Only the chronological feed can be sorted; the others arrive in (re)shuffled order. */
    val supportsSort: Boolean
        get() = this == PHOTOS

    /** Random feeds show a flat grid; the chronological feed keeps its day headers. */
    val groupsByDay: Boolean
        get() = this == PHOTOS

    /**
     * `/search/random` has no next page: the server returns a fresh random sample per request, so
     * "more" is decided by whether a full page came back.
     */
    val isRandomBacked: Boolean
        get() = this != PHOTOS
}
