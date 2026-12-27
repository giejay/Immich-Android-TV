package nl.giejay.android.tv.immich.people.assets

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

@Immutable
data class PersonAssetsUiState(
    val personId: String = "",
    val personName: String = "",
    val avatarUrl: String? = null,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val dateRangeLabel: String? = null,
    val locationLabel: String? = null,
    val sortOrder: PhotosOrder = PhotosOrder.NEWEST_OLDEST,
    val contentType: ContentType = ContentType.ALL,
    val favoritesOnly: Boolean = false,
    val isScreensaverPerson: Boolean = false,
    val dayGroups: List<AssetDayGroup> = emptyList(),
    val photoLayout: PhotoLayout = PhotoLayout.ORIGINAL,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface PersonAssetsAction {
    data object CycleSort : PersonAssetsAction
    data object CycleContentType : PersonAssetsAction
    data object ToggleFavoritesOnly : PersonAssetsAction
    data object ToggleUseInScreensaver : PersonAssetsAction
    data object LoadMore : PersonAssetsAction
    data object Refresh : PersonAssetsAction
}
