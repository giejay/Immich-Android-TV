package nl.giejay.android.tv.immich.shared.prefs

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NormalizeHostNameTest {
    @Test
    fun dropsWhitespaceAndTrailingSlashes() {
        assertThat(normalizeHostName(" https://immich.example.org/ \n")).isEqualTo("https://immich.example.org")
        assertThat(normalizeHostName("https://immich.example.org//")).isEqualTo("https://immich.example.org")
    }

    @Test
    fun dropsTheLoginPageCopiedFromTheBrowser() {
        assertThat(normalizeHostName("https://immich.example.org/auth/login"))
            .isEqualTo("https://immich.example.org")
        assertThat(normalizeHostName("https://immich.example.org/auth/login/"))
            .isEqualTo("https://immich.example.org")
        assertThat(normalizeHostName("https://immich.example.org/AUTH/Register"))
            .isEqualTo("https://immich.example.org")
    }

    @Test
    fun dropsTheQueryAndFragmentOfALoginPageCopiedFromTheBrowser() {
        assertThat(normalizeHostName("https://immich.example.org/auth/login?continue=%2Fphotos"))
            .isEqualTo("https://immich.example.org")
        assertThat(normalizeHostName("https://immich.example.org/auth/login#top"))
            .isEqualTo("https://immich.example.org")
    }

    @Test
    fun keepsAPathTheServerIsHostedUnder() {
        assertThat(normalizeHostName("https://example.org/immich")).isEqualTo("https://example.org/immich")
        assertThat(normalizeHostName("https://example.org/immich/auth/login")).isEqualTo("https://example.org/immich")
    }
}
