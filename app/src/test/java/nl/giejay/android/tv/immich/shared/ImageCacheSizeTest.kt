package nl.giejay.android.tv.immich.shared

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.DEFAULT_IMAGE_CACHE_SIZE_MB
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImageCacheSizeTest {
    @get:Rule
    val temp = TemporaryFolder()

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

    @Test
    fun discardsACacheLargerThanTheNewLimit() {
        val cache = cacheWithBytes(20L * 1024 * 1024)

        val discarded = discardCacheOverLimit(cache, limitBytes = 1024L * 1024)

        assertThat(discarded).isTrue()
        assertThat(cache.exists()).isFalse()
    }

    @Test
    fun keepsACacheThatFitsTheLimit() {
        val cache = cacheWithBytes(2L * 1024 * 1024)

        val discarded = discardCacheOverLimit(cache, limitBytes = 5L * 1024 * 1024)

        assertThat(discarded).isFalse()
        assertThat(cache.listFiles()).isNotEmpty()
    }

    @Test
    fun ignoresAMissingCacheDirectory() {
        assertThat(discardCacheOverLimit(temp.root.resolve("missing"), limitBytes = 1L)).isFalse()
    }

    private fun cacheWithBytes(bytes: Long) = temp.newFolder("image_manager_disk_cache").also {
        it.resolve("entry.0").writeBytes(ByteArray(bytes.toInt()))
    }
}
