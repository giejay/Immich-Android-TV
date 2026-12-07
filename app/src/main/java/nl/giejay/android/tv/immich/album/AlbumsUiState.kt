package nl.giejay.android.tv.immich.album

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.AlbumsOrder
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import java.time.Instant

enum class AlbumFilter {
    ALL,
    OWNED,
    SHARED,
}

@Immutable
data class AlbumGridItem(
    val card: MediaCardModel,
    val assetCount: Int,
    val shared: Boolean = false,
    val ownerName: String? = null,
    /** Drives the design's `"· updated today"` suffix; resolved into text by the card. */
    val updatedAt: Instant? = null,
    /** Fallback `"· Jun 2023"` suffix when the album was not updated today. */
    val startDate: Instant? = null,
)

@Immutable
data class AlbumsUiState(
    val items: List<AlbumGridItem> = emptyList(),
    val totalCount: Int = 0,
    val ownedCount: Int = 0,
    val sharedCount: Int = 0,
    val filter: AlbumFilter = AlbumFilter.ALL,
    val sortOrder: AlbumsOrder = AlbumsOrder.LAST_UPDATED,
    val selectionType: SelectionType? = null,
    val selectedCount: Int = 0,
    val searchQuery: String = "",
    val gridColumns: Int = DEFAULT_ALBUM_GRID_COLUMNS,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

const val DEFAULT_ALBUM_GRID_COLUMNS = 4
const val DENSE_ALBUM_GRID_COLUMNS = 5

sealed interface AlbumsAction {
    data class SelectFilter(val filter: AlbumFilter) : AlbumsAction
    data object CycleSort : AlbumsAction
    data class SelectSort(val order: AlbumsOrder) : AlbumsAction
    data class SetSearchQuery(val query: String) : AlbumsAction
    data object ToggleGridDensity : AlbumsAction
    data class ToggleSelection(val albumId: String) : AlbumsAction
    data object Refresh : AlbumsAction
}
