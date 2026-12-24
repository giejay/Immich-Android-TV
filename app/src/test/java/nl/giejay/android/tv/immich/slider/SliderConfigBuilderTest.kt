package nl.giejay.android.tv.immich.slider

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_AUTO_HIDE_CONTROLS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_CORRECT_VERTICAL_VIDEO_COLORS
import nl.giejay.mediaslider.config.SliderTransition
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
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

    @Test
    fun correctsVideoColoursOnlyWhenTheViewerAsksForIt() {
        PreferenceManager.init(ApplicationProvider.getApplicationContext<Context>())
        assertThat(buildViewerSliderConfig(items = emptyList()).playback.correctSwappedChroma).isFalse()

        PreferenceManager.save(SLIDER_CORRECT_VERTICAL_VIDEO_COLORS, true)

        assertThat(buildViewerSliderConfig(items = emptyList()).playback.correctSwappedChroma).isTrue()
    }

    @Test
    fun hidesPausedControlsAfterTheChosenSecondsAndNeverWhenOff() {
        PreferenceManager.init(ApplicationProvider.getApplicationContext<Context>())
        assertThat(buildViewerSliderConfig(items = emptyList()).playback.autoHideControlsWhenPaused).isFalse()

        PreferenceManager.save(SLIDER_AUTO_HIDE_CONTROLS, 4)

        val playback = buildViewerSliderConfig(items = emptyList()).playback
        assertThat(playback.autoHideControlsWhenPaused).isTrue()
        assertThat(playback.autoHideControlsMs).isEqualTo(4_000L)
    }
}
