package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder

@Immutable
data class AlbumDetailsUiState(
    val albumId: String = "",
    val albumName: String = "",
    val heroThumbnailUrl: String? = null,
    val itemCount: AlbumItemCount = AlbumItemCount.PhotosAndVideos(photos = 0, videos = 0),
    val dateRangeLabel: String? = null,
    val locationLabel: String? = null,
    val sortOrder: PhotosOrder = PhotosOrder.OLDEST_NEWEST,
    val contentType: ContentType = ContentType.ALL,
    val favoritesOnly: Boolean = false,
    val plainGrid: Boolean = false,
    val isScreensaverAlbum: Boolean = false,
    val dayGroups: List<AssetDayGroup> = emptyList(),
    val totalLoadedCount: Int = 0,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface AlbumDetailsAction {
    data object CycleSort : AlbumDetailsAction
    data object CycleContentType : AlbumDetailsAction
    data object ToggleFavoritesOnly : AlbumDetailsAction
    data object ToggleUseAsScreensaver : AlbumDetailsAction
    data object LoadMore : AlbumDetailsAction
    data object Refresh : AlbumDetailsAction
}
