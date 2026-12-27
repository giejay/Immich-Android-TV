package nl.giejay.android.tv.immich.folders

import androidx.compose.runtime.Immutable

@Immutable
data class FoldersUiState(
    /** Ancestors of the open folder, root first and the open folder last; empty at the root. */
    val breadcrumbs: List<FoldersBreadcrumb> = emptyList(),
    val currentPath: String = "",
    /** Name of the folder above [currentPath], for the "Up to …" row; empty at the root. */
    val parentName: String = "",
    val subfolders: List<FolderRow> = emptyList(),
    /** Row whose assets the preview shows; `null` while focus is not on a subfolder row. */
    val focusedFolderPath: String? = null,
    val previewFolderName: String = "",
    val previewAssets: List<FolderPreviewAsset> = emptyList(),
    val includeSubfolders: Boolean = false,
    val canPlay: Boolean = false,
    val focusRequest: FolderFocusRequest? = null,
    val isLoadingTree: Boolean = true,
    val isLoadingPreview: Boolean = false,
    val errorMessage: String? = null,
    val previewErrorMessage: String? = null,
)

@Immutable
data class FoldersBreadcrumb(val name: String, val path: String)

@Immutable
data class FolderRow(
    val name: String,
    val fullPath: String,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val subfolderCount: Int = 0,
    /** False until the folder's assets have been counted; the row then shows no subtitle. */
    val hasCounts: Boolean = false,
    /** Cover photo of the folder, i.e. its first image; `null` for an empty folder. */
    val thumbnailUrl: String? = null,
)

/** Counts and cover of one folder, derived from the assets response that was already fetched. */
@Immutable
internal data class FolderSummary(
    val photoCount: Int,
    val videoCount: Int,
    val coverAssetId: String?,
)

@Immutable
data class FolderPreviewAsset(
    val id: String,
    val thumbnailUrl: String?,
    val isVideo: Boolean,
    val contentDescription: String,
)

/** One-shot focus move the screen applies and then acknowledges with [FoldersAction.ConsumeFocusRequest]. */
@Immutable
data class FolderFocusRequest(val target: FolderFocusTarget)

sealed interface FolderFocusTarget {
    /** Focus the subfolder row for this path: the first one of an opened folder, or the folder just left. */
    data class Row(val fullPath: String) : FolderFocusTarget

    /** Focus the "Up to …" row, e.g. after opening a folder without subfolders. */
    data object Up : FolderFocusTarget

    /** Focus this preview tile, e.g. the photo that was last shown in the slider. */
    data class Asset(val id: String) : FolderFocusTarget
}

sealed interface FoldersAction {
    data class OpenFolder(val fullPath: String) : FoldersAction
    data class FocusFolder(val fullPath: String?) : FoldersAction
    data object StepUp : FoldersAction
    data class NavigateTo(val fullPath: String) : FoldersAction
    data object ToggleIncludeSubfolders : FoldersAction

    /** The slider shows this asset; it gets focus when the user comes back to the folder browser. */
    data class RestoreFocusTo(val assetId: String) : FoldersAction
    data object ConsumeFocusRequest : FoldersAction
    data object Refresh : FoldersAction
}
