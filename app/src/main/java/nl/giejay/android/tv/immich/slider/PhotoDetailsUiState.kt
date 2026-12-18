package nl.giejay.android.tv.immich.slider

import androidx.compose.runtime.Immutable

@Immutable
data class PhotoDetailPerson(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
)

@Immutable
data class PhotoDetailAlbum(
    val id: String,
    val name: String,
)

@Immutable
data class PhotoDetailsUiState(
    val isOpen: Boolean = false,
    val isPaused: Boolean = true,
    val wasPlayingBeforeOpen: Boolean = false,
    val isLoading: Boolean = false,
    val assetId: String? = null,
    val fileName: String = "",
    val counterText: String = "",
    val dateTimeText: String? = null,
    val relativeAgeText: String? = null,
    val locationText: String? = null,
    val coordinatesText: String? = null,
    val cameraTitle: String? = null,
    val cameraSpecs: String? = null,
    val people: List<PhotoDetailPerson> = emptyList(),
    val description: String? = null,
    val albums: List<PhotoDetailAlbum> = emptyList(),
    val folderPath: String? = null,
    val errorMessage: String? = null,
)
