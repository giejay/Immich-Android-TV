package nl.giejay.android.tv.immich.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.ALBUMS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.AlbumsOrder
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.CHANNEL_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import nl.giejay.android.tv.immich.shared.prefs.StringSetPref
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L
private const val THUMBNAIL_FORMAT = "thumbnail"

/**
 * How the picker was opened. [initiallySelectedIds] is the selection as it was at that moment:
 * toggling an album must not reorder the grid under the D-pad, so the selected-first grouping
 * stays fixed for the screen's lifetime.
 */
private data class PickerConfig(
    val type: SelectionType,
    val initiallySelectedIds: Set<String>,
)

/**
 * Transient in-memory screen state (loaded albums, active filter/search/grid density, and
 * loading/error status), combined with persisted [AppPreferences] flows and [PickerConfig] to
 * build [AlbumsUiState].
 */
private data class AlbumsLoadState(
    val albums: List<Album> = emptyList(),
    val filter: AlbumFilter = AlbumFilter.ALL,
    val searchQuery: String = "",
    val gridColumns: Int = DEFAULT_ALBUM_GRID_COLUMNS,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlbumsViewModel @Inject constructor(
    private val repository: AlbumRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val loadState = MutableStateFlow(AlbumsLoadState())
    private val pickerConfigFlow = MutableStateFlow<PickerConfig?>(null)

    private val selectedIdsFlow = pickerConfigFlow.flatMapLatest { config ->
        val pref = config?.type?.toPref()
        // Regular browse mode is not backed by a selection pref, so emit an empty set.
        if (pref != null) preferences.observe(pref) else flowOf(emptySet())
    }

    val uiState: StateFlow<AlbumsUiState> = combine(
        loadState,
        preferences.observe(ALBUMS_SORTING),
        preferences.observe(SLIDER_LOAD_EDITED_PHOTO),
        pickerConfigFlow,
        selectedIdsFlow,
    ) { state, sortOrder, loadEdited, pickerConfig, selectedIds ->
        buildUiState(state, sortOrder, loadEdited, pickerConfig, selectedIds, preferences.hostName)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AlbumsUiState(sortOrder = preferences.get(ALBUMS_SORTING)),
    )

    init {
        refresh()
    }

    fun configureSelection(selectionType: SelectionType?) {
        // Switching back to regular browse mode clears the picker snapshot and pref subscription.
        if (selectionType == null) {
            pickerConfigFlow.value = null
            return
        }
        // Called on every onCreateView; re-snapshotting here would unfreeze the picker's order.
        if (pickerConfigFlow.value?.type == selectionType) return
        pickerConfigFlow.value = PickerConfig(selectionType, preferences.get(selectionType.toPref()))
    }

    fun onAction(action: AlbumsAction) {
        // Filter/search/density mutate transient screen state; sort order and toggles persist to prefs.
        when (action) {
            is AlbumsAction.SelectFilter -> loadState.value = loadState.value.copy(filter = action.filter)
            AlbumsAction.CycleSort -> cycleSortOrder()
            is AlbumsAction.SelectSort -> preferences.save(ALBUMS_SORTING, action.order)
            is AlbumsAction.SetSearchQuery -> loadState.value = loadState.value.copy(searchQuery = action.query)
            AlbumsAction.ToggleGridDensity -> loadState.value = loadState.value.copy(
                gridColumns = if (loadState.value.gridColumns == DEFAULT_ALBUM_GRID_COLUMNS) {
                    DENSE_ALBUM_GRID_COLUMNS
                } else {
                    DEFAULT_ALBUM_GRID_COLUMNS
                },
            )
            is AlbumsAction.ToggleSelection -> toggleSelection(action.albumId)
            AlbumsAction.Refresh -> refresh()
        }
    }

    /** Returns true if [albumId] is now selected after toggling. */
    fun toggleSelection(albumId: String): Boolean {
        val pref = pickerConfigFlow.value?.type?.toPref() ?: return false
        val current = preferences.get(pref)
        val nowSelected = albumId !in current
        preferences.save(pref, if (nowSelected) current + albumId else current - albumId)
        return nowSelected
    }

    private fun cycleSortOrder() {
        val entries = AlbumsOrder.entries
        val current = preferences.get(ALBUMS_SORTING)
        val next = entries[(entries.indexOf(current) + 1) % entries.size]
        preferences.save(ALBUMS_SORTING, next)
    }

    private fun refresh() {
        loadState.value = loadState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            repository.loadAlbums().fold(
                ifLeft = { error ->
                    loadState.value = loadState.value.copy(isLoading = false, errorMessage = error)
                },
                ifRight = { albums ->
                    loadState.value = loadState.value.copy(
                        albums = albums,
                        isLoading = false,
                        errorMessage = null,
                    )
                },
            )
        }
    }
}

private fun SelectionType.toPref(): StringSetPref = when (this) {
    SelectionType.SET_SCREENSAVER -> SCREENSAVER_ALBUMS
    SelectionType.EXCLUDED_ALBUMS -> EXCLUDE_ASSETS_IN_ALBUM
    SelectionType.SET_CHANNEL_ALBUMS -> CHANNEL_ALBUMS
}

private fun buildUiState(
    state: AlbumsLoadState,
    sortOrder: AlbumsOrder,
    loadEdited: Boolean,
    pickerConfig: PickerConfig?,
    selectedIds: Set<String>,
    hostName: String,
): AlbumsUiState {
    val selectionType = pickerConfig?.type
    val all = state.albums
    val sharedCount = all.count { it.shared }
    val ownedCount = all.size - sharedCount
    // Apply ownership filter before search so tab counts (owned/shared) remain independent of query.
    val byFilter = when (state.filter) {
        AlbumFilter.ALL -> all
        AlbumFilter.OWNED -> all.filterNot { it.shared }
        AlbumFilter.SHARED -> all.filter { it.shared }
    }
    val query = state.searchQuery.trim()
    val filtered = if (query.isEmpty()) {
        // Blank/whitespace-only query shows the full ownership-filtered list without string scanning.
        byFilter
    } else {
        byFilter.filter { it.albumName.contains(query, ignoreCase = true) }
    }
    // Order uses the snapshot from when the picker opened so toggling items updates badges and
    // selectedCount in place without jumping focused grid items around.
    val sorted = sortAlbums(
        albums = filtered,
        sortOrder = sortOrder,
        selectionMode = selectionType != null,
        pinnedFirstIds = pickerConfig?.initiallySelectedIds ?: emptySet(),
    )
    val items = sorted.map { album ->
        AlbumGridItem(
            card = MediaCardModel(
                id = album.id,
                title = album.albumName,
                thumbnailUrl = ApiUtil.getThumbnailUrl(
                    hostName = hostName,
                    assetId = album.albumThumbnailAssetId,
                    format = THUMBNAIL_FORMAT,
                    loadEdited = loadEdited,
                ),
                selected = selectionType != null && album.id in selectedIds,
            ),
            assetCount = album.assetCount,
            shared = album.shared,
            ownerName = album.owner?.name?.takeIf { it.isNotBlank() },
            updatedAt = album.updatedAt.toInstant(),
            startDate = album.startDate?.toInstant(),
        )
    }
    return AlbumsUiState(
        items = items,
        totalCount = all.size,
        ownedCount = ownedCount,
        sharedCount = sharedCount,
        filter = state.filter,
        sortOrder = sortOrder,
        selectionType = selectionType,
        selectedCount = selectedIds.size,
        searchQuery = state.searchQuery,
        gridColumns = state.gridColumns,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
    )
}

private fun sortAlbums(
    albums: List<Album>,
    sortOrder: AlbumsOrder,
    selectionMode: Boolean,
    pinnedFirstIds: Set<String>,
): List<Album> {
    val sorted = albums.sortedWith(sortOrder.sort)
    // In regular browse mode, keep pure sortOrder without pinning any selection group to the top.
    if (!selectionMode) return sorted
    val (pinned, rest) = sorted.partition { it.id in pinnedFirstIds }
    return pinned + rest
}
