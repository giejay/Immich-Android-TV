package nl.giejay.android.tv.immich.album

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.AlbumsOrder
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel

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
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

sealed interface AlbumsAction {
    data class SelectFilter(val filter: AlbumFilter) : AlbumsAction
    data object CycleSort : AlbumsAction
    data class SelectSort(val order: AlbumsOrder) : AlbumsAction
    data class ToggleSelection(val albumId: String) : AlbumsAction
    data object Refresh : AlbumsAction
}
