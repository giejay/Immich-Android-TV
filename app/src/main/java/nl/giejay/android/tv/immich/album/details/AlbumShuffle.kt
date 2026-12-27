package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Asset

/**
 * An album in a new random order, for the slideshow.
 *
 * @param loadMore gets the next assets and whether there are more after them; null when
 * [firstAssets] is the whole album
 */
class AlbumShuffle(
    val firstAssets: List<Asset>,
    val loadMore: (suspend () -> Pair<List<Asset>, Boolean>)? = null,
)
