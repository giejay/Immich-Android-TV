package nl.giejay.android.tv.immich.slider

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

class PhotoDetailsFormatterTest {

    @Test
    fun formatsLocationAndCoordinatesProperly() {
        assertThat(PhotoDetailsFormatter.formatLocation("Positano", "Campania", "Italy"))
            .isEqualTo("Positano, Campania, Italy")
        assertThat(PhotoDetailsFormatter.formatLocation("Tokyo", "Tokyo", "Japan"))
            .isEqualTo("Tokyo, Japan")
        assertThat(PhotoDetailsFormatter.formatCoordinates(40.6281, -105.6151))
            .isEqualTo("40.6281° N, 105.6151° W")
        assertThat(PhotoDetailsFormatter.formatCoordinates(null, 10.0)).isNull()
    }

    @Test
    fun formatsCameraTitleAndSpecsWithoutDuplicatingMake() {
        assertThat(PhotoDetailsFormatter.formatCameraTitle("Sony", "Sony ILCE-7CM2", 24.0))
            .isEqualTo("Sony ILCE-7CM2 · 24 mm")
        assertThat(PhotoDetailsFormatter.formatCameraTitle("Apple", "iPhone 14 Pro", 24.0))
            .isEqualTo("Apple iPhone 14 Pro · 24 mm")

        val exif = AssetExifInfo(
            fNumber = 1.78,
            exposureTime = "1/2000",
            iso = 50,
            exifImageWidth = 4032,
            exifImageHeight = 3024,
        )
        assertThat(PhotoDetailsFormatter.formatCameraSpecs(exif))
            .isEqualTo("ƒ/1.78 · 1/2000 s · ISO 50 · 4032 × 3024")
    }

    @Test
    fun formatsRelativeAgeAndStripsUploadPrefixFromFolderPath() {
        val anniversary = Date.from(LocalDate.of(2023, 6, 17).atStartOfDay(ZoneOffset.UTC).toInstant())
        assertThat(
            PhotoDetailsFormatter.formatRelativeAge(
                anniversary,
                today = LocalDate.of(2026, 6, 17),
                zone = ZoneOffset.UTC,
            ),
        ).isEqualTo("3 years ago today")
        assertThat(
            PhotoDetailsFormatter.formatRelativeAge(
                anniversary,
                today = LocalDate.of(2026, 8, 1),
                zone = ZoneOffset.UTC,
            ),
        ).isEqualTo("3 years ago")
        assertThat(PhotoDetailsFormatter.extractFolderPath("/usr/src/app/upload/library/2026/07/Italy/IMG_0101.JPG"))
            .isEqualTo("/2026/07/Italy")
    }
}
