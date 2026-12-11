package nl.giejay.android.tv.immich.shared

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.DEFAULT_IMAGE_CACHE_SIZE_MB
import org.junit.Test

class ImageCacheSizeTest {
    @Test
    fun convertsMegabytesToBytes() {
        assertThat(imageCacheBytes(50)).isEqualTo(50L * 1024 * 1024)
        assertThat(imageCacheBytes(1000)).isEqualTo(1000L * 1024 * 1024)
    }

    @Test
    fun neverReturnsAZeroOrNegativeBudgetForABadStoredValue() {
        assertThat(imageCacheBytes(0)).isEqualTo(1024L * 1024)
        assertThat(imageCacheBytes(-5)).isEqualTo(1024L * 1024)
    }

    @Test
    fun keepsGlidesOwnDefaultSoExistingInstallsAreUnchanged() {
        assertThat(imageCacheBytes(DEFAULT_IMAGE_CACHE_SIZE_MB)).isEqualTo(250L * 1024 * 1024)
    }
}
