package nl.giejay.android.tv.immich.slider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import javax.inject.Inject

@HiltViewModel
class PhotoDetailsViewModel @Inject constructor(
    private val repository: PhotoDetailsRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoDetailsUiState())
    val uiState: StateFlow<PhotoDetailsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun open(
        assetId: String,
        slideIndex: Int,
        totalCount: Int,
        isPaused: Boolean,
        wasPlayingBeforeOpen: Boolean,
    ) {
        loadJob?.cancel()
        val counter = if (totalCount > 0) "${slideIndex + 1} / $totalCount" else ""
        _uiState.value = PhotoDetailsUiState(
            isOpen = true,
            isPaused = isPaused,
            wasPlayingBeforeOpen = wasPlayingBeforeOpen,
            isLoading = true,
            assetId = assetId,
            counterText = counter,
        )
        loadJob = viewModelScope.launch {
            repository.loadDetails(assetId).fold(
                ifLeft = { message ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                },
                ifRight = { raw ->
                    _uiState.update { current ->
                        if (current.assetId != assetId || !current.isOpen) {
                            current
                        } else {
                            mapDetails(current, raw, preferences.hostName)
                        }
                    }
                },
            )
        }
    }

    /** Closes the sheet and returns whether the caller should resume slideshow playback. */
    fun close(): Boolean {
        loadJob?.cancel()
        val shouldResume = _uiState.value.wasPlayingBeforeOpen
        _uiState.value = PhotoDetailsUiState(isOpen = false)
        return shouldResume
    }

    private fun mapDetails(
        current: PhotoDetailsUiState,
        raw: PhotoDetailsRaw,
        hostName: String,
    ): PhotoDetailsUiState {
        val asset = raw.asset
        val exif = asset.exifInfo
        val captureDate = exif?.dateTimeOriginal ?: asset.fileCreatedAt
        val people = asset.people.orEmpty()
            .mapNotNull { person ->
                val name = person.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val personId = person.id.toString()
                PhotoDetailPerson(
                    id = personId,
                    name = name,
                    thumbnailUrl = ApiUtil.getPersonThumbnail(hostName, personId),
                )
            }
        val albums = raw.albums.map { PhotoDetailAlbum(id = it.id, name = it.albumName) }
        return current.copy(
            isLoading = false,
            errorMessage = null,
            fileName = asset.originalFileName
                ?: asset.originalPath?.substringAfterLast('/')?.takeIf { it.isNotEmpty() }
                ?: asset.deviceAssetId.orEmpty(),
            dateTimeText = PhotoDetailsFormatter.formatDateTime(captureDate),
            relativeAgeText = PhotoDetailsFormatter.formatRelativeAge(captureDate),
            locationText = PhotoDetailsFormatter.formatLocation(exif?.city, exif?.state, exif?.country),
            coordinatesText = PhotoDetailsFormatter.formatCoordinates(exif?.latitude, exif?.longitude),
            cameraTitle = PhotoDetailsFormatter.formatCameraTitle(exif?.make, exif?.model, exif?.focalLength),
            cameraSpecs = PhotoDetailsFormatter.formatCameraSpecs(exif),
            people = people,
            description = exif?.description?.trim()?.takeIf { it.isNotEmpty() },
            albums = albums,
            folderPath = PhotoDetailsFormatter.extractFolderPath(asset.originalPath),
        )
    }
}
