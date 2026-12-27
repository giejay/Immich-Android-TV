package nl.giejay.android.tv.immich.assets.feed

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

@Immutable
data class AssetFeedUiState(
    val source: AssetFeedSource = AssetFeedSource.PHOTOS,
    val dayGroups: List<AssetDayGroup> = emptyList(),
    val photoLayout: PhotoLayout = PhotoLayout.ORIGINAL,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val sortOrder: PhotosOrder = PhotosOrder.NEWEST_OLDEST,
    val contentType: ContentType = ContentType.ALL,
    val favoritesOnly: Boolean = false,
    /** Recent feed window, shown in its subtitle. */
    val monthsBack: Int = 0,
    /** Seasonal feed window, shown in its subtitle. */
    val yearsBack: Int = 0,
    val periodDays: Int = 0,
)

sealed interface AssetFeedAction {
    /** Cycles newest/oldest; only [AssetFeedSource.PHOTOS] offers it. */
    data object CycleSort : AssetFeedAction
    data object CycleContentType : AssetFeedAction
    data object ToggleFavoritesOnly : AssetFeedAction

    /** Fetches a fresh random sample for the random-backed feeds. */
    data object Reshuffle : AssetFeedAction
    data object LoadMore : AssetFeedAction
    data object Refresh : AssetFeedAction
}
