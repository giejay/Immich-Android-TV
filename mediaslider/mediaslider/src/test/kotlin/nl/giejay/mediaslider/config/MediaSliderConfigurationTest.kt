package nl.giejay.mediaslider.config

import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayZone
import org.junit.Test

class MediaSliderConfigurationTest {

    @Test
    fun groupedConfigDefaultsAndGradientOverlayVisibilityWorkAsExpected() {
        val emptyOverlayConfig = MediaSliderConfiguration(
            effects = EffectsConfig(gradiantOverlay = true),
        )
        assertThat(emptyOverlayConfig.isGradiantOverlayVisible).isFalse()

        val bottomOverlay = OverlayLayout(
            zones = mapOf(OverlayZone.BOTTOM_LEFT to listOf(OverlayField(MetaDataType.FILENAME))),
        )
        val visibleOverlayConfig = MediaSliderConfiguration(
            effects = EffectsConfig(gradiantOverlay = true),
            overlay = bottomOverlay,
        )
        assertThat(visibleOverlayConfig.isGradiantOverlayVisible).isTrue()
        assertThat(visibleOverlayConfig.playback.interval).isEqualTo(6)
        assertThat(visibleOverlayConfig.image.isOnlyUseThumbnails).isTrue()
    }
}
