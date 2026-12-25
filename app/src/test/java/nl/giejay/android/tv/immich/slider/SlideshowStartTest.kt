package nl.giejay.android.tv.immich.slider

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SlideshowStartTest {

    @Test
    fun playButtonStartsPlaying() {
        assertThat(ImmichMediaSliderArgs(autoPlay = true).startsPlayingOnOpen()).isTrue()
    }

    @Test
    fun memoriesStartPlaying() {
        assertThat(ImmichMediaSliderArgs(timelineView = true).startsPlayingOnOpen()).isTrue()
    }

    @Test
    fun openedPhotoStaysOnScreen() {
        assertThat(ImmichMediaSliderArgs().startsPlayingOnOpen()).isFalse()
    }

    @Test
    fun pausedSlideshowStaysPausedAfterReturningFromAnotherScreen() {
        val args = ImmichMediaSliderArgs(autoPlay = true)

        assertThat(args.startsPlaying(isReturning = true, wasPlaying = false)).isFalse()
    }

    @Test
    fun playingSlideshowContinuesAfterReturningFromAnotherScreen() {
        val args = ImmichMediaSliderArgs(autoPlay = false)

        assertThat(args.startsPlaying(isReturning = true, wasPlaying = true)).isTrue()
    }

    private fun ImmichMediaSliderArgs.startsPlayingOnOpen() = startsPlaying(isReturning = false, wasPlaying = false)
}
