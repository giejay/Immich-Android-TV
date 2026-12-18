package nl.giejay.android.tv.immich.slider

import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.config.SliderTransition
import org.junit.Test

class SliderConfigBuilderTest {

    @Test
    fun slideTransitionClearsResidualZoomEffect() {
        val (transition, zoomPercent) = resolveTransitionAndZoom(animateSlide = true, zoomPercent = 50)

        assertThat(transition).isEqualTo(SliderTransition.SLIDE)
        assertThat(zoomPercent).isEqualTo(0)
    }

    @Test
    fun kenBurnsKeepsZoomEffectAndUsesCutTransition() {
        val (transition, zoomPercent) = resolveTransitionAndZoom(animateSlide = false, zoomPercent = 30)

        assertThat(transition).isEqualTo(SliderTransition.CUT)
        assertThat(zoomPercent).isEqualTo(30)
    }

    @Test
    fun fadeTransitionUsesZeroZoom() {
        val (transition, zoomPercent) = resolveTransitionAndZoom(animateSlide = false, zoomPercent = 0)

        assertThat(transition).isEqualTo(SliderTransition.FADE)
        assertThat(zoomPercent).isEqualTo(0)
    }
}
