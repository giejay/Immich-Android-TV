package nl.giejay.android.tv.immich.slider

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoDetailsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakePhotoDetailsRepository(
        var nextResult: Either<String, PhotoDetailsRaw>,
    ) : PhotoDetailsRepository {
        val requestedIds = mutableListOf<String>()

        override suspend fun loadDetails(assetId: String): Either<String, PhotoDetailsRaw> {
            requestedIds += assetId
            return nextResult
        }
    }

    private fun preferences() = FakeAppPreferences(
        mapOf(HOST_NAME.key() to "https://photos.example.com"),
    )

    private fun sampleRawDetails(capturedAt: Date): PhotoDetailsRaw = PhotoDetailsRaw(
        asset = Asset(
            id = "asset-101",
            type = "IMAGE",
            fileCreatedAt = capturedAt,
            deviceAssetId = "fallback.jpg",
            originalPath = "/usr/src/app/upload/library/2023/07/Italy/IMG_0101.JPG",
            originalFileName = "IMG_0101.JPG",
            exifInfo = AssetExifInfo(
                city = "Positano",
                state = "Campania",
                country = "Italy",
                latitude = 40.6281,
                longitude = 14.4850,
                make = "Sony",
                model = "ILCE-7CM2",
                focalLength = 24.0,
                fNumber = 1.8,
                exposureTime = "1/1250",
                iso = 100,
                exifImageWidth = 6000,
                exifImageHeight = 4000,
                description = "Golden hour over the cliffs",
                dateTimeOriginal = capturedAt,
            ),
            people = listOf(
                Person(id = UUID.fromString("00000000-0000-0000-0000-000000000001"), name = "Emma"),
                Person(id = UUID.fromString("00000000-0000-0000-0000-000000000002"), name = null),
            ),
        ),
        albums = listOf(
            Album(
                id = "alb-1",
                albumName = "Summer in Italy",
                albumThumbnailAssetId = "asset-101",
                updatedAt = capturedAt,
                assetCount = 12,
            ),
        ),
    )

    @Test
    fun openLoadsMetadataAlbumsAndFolderAndCloseReturnsResumeFlag() = runTest {
        val capturedAt = Date.from(
            LocalDateTime.of(2023, 7, 14, 18, 42).atZone(ZoneId.systemDefault()).toInstant(),
        )
        val repository = FakePhotoDetailsRepository(Either.Right(sampleRawDetails(capturedAt)))
        val viewModel = PhotoDetailsViewModel(repository, preferences())

        viewModel.open(
            assetId = "asset-101",
            slideIndex = 13,
            totalCount = 48,
            isPaused = true,
            wasPlayingBeforeOpen = true,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(repository.requestedIds).containsExactly("asset-101")
        assertThat(state.isOpen).isTrue()
        assertThat(state.isPaused).isTrue()
        assertThat(state.isLoading).isFalse()
        assertThat(state.fileName).isEqualTo("IMG_0101.JPG")
        assertThat(state.counterText).isEqualTo("14 / 48")
        assertThat(state.locationText).isEqualTo("Positano, Campania, Italy")
        assertThat(state.coordinatesText).isEqualTo("40.6281° N, 14.4850° E")
        assertThat(state.cameraTitle).isEqualTo("Sony ILCE-7CM2 · 24 mm")
        assertThat(state.cameraSpecs).isEqualTo("ƒ/1.8 · 1/1250 s · ISO 100 · 6000 × 4000")
        assertThat(state.people.map { it.name }).containsExactly("Emma")
        assertThat(state.description).isEqualTo("Golden hour over the cliffs")
        assertThat(state.albums).containsExactly(PhotoDetailAlbum("alb-1", "Summer in Italy"))
        assertThat(state.folderPath).isEqualTo("/2023/07/Italy")

        assertThat(viewModel.close()).isTrue()
        assertThat(viewModel.uiState.value.isOpen).isFalse()
    }

    @Test
    fun openSurfacesRepositoryErrorAndCloseReturnsFalseWhenPaused() = runTest {
        val repository = FakePhotoDetailsRepository(Either.Left("Failed to fetch asset metadata"))
        val viewModel = PhotoDetailsViewModel(repository, preferences())

        viewModel.open(
            assetId = "asset-err",
            slideIndex = 0,
            totalCount = 1,
            isPaused = true,
            wasPlayingBeforeOpen = false,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isOpen).isTrue()
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorMessage).isEqualTo("Failed to fetch asset metadata")

        assertThat(viewModel.close()).isFalse()
        assertThat(viewModel.uiState.value.isOpen).isFalse()
    }
}
