package nl.giejay.android.tv.immich.shared.prefs

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SlideshowTransitionTest {

    @Test
    fun slideAnimationWinsOverAZoomEffect() {
        assertThat(SlideshowTransition.of(slideAnimation = true, zoomPercent = 50))
            .isEqualTo(SlideshowTransition.SLIDE)
    }

    @Test
    fun zoomWithoutSlideAnimationIsKenBurns() {
        assertThat(SlideshowTransition.of(slideAnimation = false, zoomPercent = 50))
            .isEqualTo(SlideshowTransition.KEN_BURNS)
    }

    @Test
    fun neitherSlideNorZoomIsAFade() {
        assertThat(SlideshowTransition.of(slideAnimation = false, zoomPercent = 0))
            .isEqualTo(SlideshowTransition.FADE)
    }

    @Test
    fun everyPresetOffersATitle() {
        assertThat(SlideshowTransition.entries.map { it.titleRes }).doesNotContain(0)
    }
}
