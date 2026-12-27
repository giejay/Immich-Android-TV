package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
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
    /** The chosen grouping; it has no effect while [hasDays] is false. */
    val groupByDay: Boolean = true,
    val photoLayout: PhotoLayout = PhotoLayout.ORIGINAL,
    val isScreensaverAlbum: Boolean = false,
    val dayGroups: List<AssetDayGroup> = emptyList(),
    val totalLoadedCount: Int = 0,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
) {
    /** Random order scatters the photos of a day, so there is nothing to group by. */
    val hasDays: Boolean get() = sortOrder != PhotosOrder.RANDOM

    /** Whether some photos of the album are left out. */
    val isFiltered: Boolean get() = favoritesOnly || contentType != ContentType.ALL
}

sealed interface AlbumDetailsAction {
    data class SelectSort(val order: PhotosOrder) : AlbumDetailsAction
    data class SelectContentType(val type: ContentType) : AlbumDetailsAction
    data class SelectPhotoLayout(val layout: PhotoLayout) : AlbumDetailsAction
    data object ToggleGroupByDay : AlbumDetailsAction
    data object ToggleFavoritesOnly : AlbumDetailsAction
    data object ToggleUseAsScreensaver : AlbumDetailsAction
    data object LoadMore : AlbumDetailsAction
    data object Refresh : AlbumDetailsAction
}
