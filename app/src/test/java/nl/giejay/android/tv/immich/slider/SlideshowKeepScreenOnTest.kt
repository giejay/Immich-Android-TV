package nl.giejay.android.tv.immich.slider

import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.FragmentActivity
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.viewpager.widget.ViewPager
import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.PlaybackConfig
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.view.MediaSliderController
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** The TV starts its screensaver over a slideshow that does not keep the screen on (#370). */
@RunWith(RobolectricTestRunner::class)
class SlideshowKeepScreenOnTest {

    private val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()

    // Hilt gives fragments, and so the slideshow, a wrapped context instead of the activity itself.
    private val fragmentContext = ContextWrapper(activity)

    @Test
    fun playingSlideshowKeepsTheScreenOnUntilItIsPaused() {
        val controller = controllerFor(SliderItemType.IMAGE)
        assertThat(isScreenKeptOn()).isFalse()

        controller.toggleSlideshow(false)
        assertThat(isScreenKeptOn()).isTrue()

        controller.toggleSlideshow(false)
        assertThat(isScreenKeptOn()).isFalse()
    }

    @Test
    fun playingSlideshowKeepsTheScreenOnAfterMovingToAnotherSlide() {
        val controller = controllerFor(SliderItemType.IMAGE)
        controller.toggleSlideshow(false)

        // The slider stops the previous slide's player each time a slide settles.
        controller.stopPlayer()

        assertThat(isScreenKeptOn()).isTrue()
    }

    @Test
    fun playingSlideshowKeepsTheScreenOnAfterAVideoFails() {
        val controller = controllerFor(SliderItemType.VIDEO)
        controller.toggleSlideshow(false)

        controller.onPlayerError(PlaybackException("broken", null, PlaybackException.ERROR_CODE_UNSPECIFIED))

        assertThat(isScreenKeptOn()).isTrue()
    }

    @Test
    fun videoOutsideASlideshowKeepsTheScreenOnOnlyWhileItPlays() {
        val controller = controllerFor(SliderItemType.VIDEO)
        controller.setCurrentPlayer(playerThatIs(playing = true))
        controller.onIsPlayingChanged(true)
        assertThat(isScreenKeptOn()).isTrue()

        controller.setCurrentPlayer(playerThatIs(playing = false))
        controller.onIsPlayingChanged(false)
        assertThat(isScreenKeptOn()).isFalse()
    }

    @Test
    fun closedSlideshowLetsTheScreenTurnOffEvenIfASlideSettlesLate() {
        val controller = controllerFor(SliderItemType.IMAGE)
        controller.toggleSlideshow(false)

        controller.onDestroy()
        assertThat(isScreenKeptOn()).isFalse()

        controller.stopPlayer()
        assertThat(isScreenKeptOn()).isFalse()
    }

    private fun controllerFor(type: SliderItemType): MediaSliderController {
        val root = ConstraintLayout(activity).also { activity.setContentView(it) }
        val item = SliderItem(
            id = "asset-1",
            url = "https://example.com/1",
            type = type,
            orientation = 0,
            metaData = emptyMap(),
            thumbnailUrl = null,
            isPanorama = false,
        )
        return MediaSliderController(
            context = fragmentContext,
            mainHandler = Handler(Looper.getMainLooper()),
            pager = ViewPager(activity),
            playButtonView = View(activity),
            controllerRootView = root,
        ).apply {
            initialize(
                MediaSliderConfiguration(
                    items = listOf(SliderItemViewHolder(item)),
                    playback = PlaybackConfig(interval = 5),
                ),
            )
        }
    }

    private fun playerThatIs(playing: Boolean): ExoPlayer = mock { on { isPlaying } doReturn playing }

    private fun isScreenKeptOn(): Boolean =
        activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
}
