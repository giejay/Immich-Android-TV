package nl.giejay.android.tv.immich.shared.util

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import org.junit.Test

class AssetDisplayRatioTest {

    private fun exif(width: Int?, height: Int?, orientation: Int? = null) =
        AssetExifInfo(exifImageWidth = width, exifImageHeight = height, orientation = orientation)

    private fun asset(exif: AssetExifInfo?, width: Int? = null, height: Int? = null) =
        Asset(id = "a", type = "IMAGE", exifInfo = exif, width = width, height = height)

    @Test
    fun theSizeAsShownWinsFromTheStoredSize() {
        val rotatedPortrait = asset(exif(4000, 3000, orientation = 6), width = 3000, height = 4000)

        assertThat(rotatedPortrait.displayRatio()).isEqualTo(0.75)
    }

    @Test
    fun olderServersOnlySendTheStoredSizeSoQuarterTurnsAreSwapped() {
        listOf(5, 6, 7, 8, 90, -90).forEach { orientation ->
            assertThat(asset(exif(4000, 3000, orientation)).displayRatio()).isEqualTo(0.75)
        }
        listOf(null, 1, 3, 180).forEach { orientation ->
            assertThat(asset(exif(3000, 4000, orientation)).displayRatio()).isEqualTo(0.75)
        }
    }

    @Test
    fun aMissingSizeHasNoRatio() {
        assertThat(asset(exif = null).displayRatio()).isNull()
        assertThat(asset(exif(4000, null)).displayRatio()).isNull()
        assertThat(asset(exif(0, 0)).displayRatio()).isNull()
        assertThat(asset(exif(0, 3000)).displayRatio()).isNull()
        assertThat(asset(exif(4000, 0)).displayRatio()).isNull()
    }
}
