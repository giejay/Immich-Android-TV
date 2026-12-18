package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

/** One page request for an asset feed; every value comes from [AppPreferences]. */
data class AssetFeedQuery(
    val source: AssetFeedSource,
    val page: Int,
    val pageCount: Int,
    val order: PhotosOrder = PhotosOrder.NEWEST_OLDEST,
    val contentType: ContentType = ContentType.ALL,
    val favoritesOnly: Boolean = false,
    val monthsBack: Int = 0,
    val yearsBack: Int = 0,
    val periodDays: Int = 0,
)

data class AssetFeedPage(
    val assets: List<Asset>,
    val hasMore: Boolean,
)

interface AssetFeedRepository {
    suspend fun loadFeed(query: AssetFeedQuery): Either<String, AssetFeedPage>
}
