package nl.giejay.android.tv.immich.slider

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.FragmentActivity
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import com.google.common.truth.Truth.assertThat
import com.zeuskartik.mediaslider.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import nl.giejay.mediaslider.config.EffectsConfig
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.PlaybackConfig
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.plugin.ControlsOverlayPlugin
import nl.giejay.mediaslider.plugin.SliderViewPluginContext
import nl.giejay.mediaslider.view.MediaSliderController
import nl.giejay.mediaslider.view.SlideshowDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.concurrent.TimeUnit

private const val INTERVAL_SECONDS = 5
private const val MIDDLE = 1

/** The "◀ Slideshow ▶" buttons on a photo or video in the middle of three items (#378). */
@RunWith(RobolectricTestRunner::class)
class SlideshowDirectionTest {

    private val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
    private val root = ConstraintLayout(activity).also { activity.setContentView(it) }
    private val pager = ViewPager(activity).apply { adapter = EmptyPages(count = 3) }
    private val plugin = ControlsOverlayPlugin()
    private lateinit var controller: MediaSliderController

    @Test
    fun forwardButtonMovesOnFromTheCurrentPhoto() {
        openMiddleItem(SliderItemType.IMAGE)

        press(R.id.slider_ctrl_slideshow_forward)
        waitSeconds(INTERVAL_SECONDS)

        assertThat(controller.runningDirection).isEqualTo(SlideshowDirection.FORWARD)
        assertThat(pager.currentItem).isEqualTo(MIDDLE + 1)
    }

    @Test
    fun backwardButtonMovesBackFromTheCurrentPhoto() {
        openMiddleItem(SliderItemType.IMAGE)

        press(R.id.slider_ctrl_slideshow_backward)
        waitSeconds(INTERVAL_SECONDS)

        assertThat(controller.runningDirection).isEqualTo(SlideshowDirection.BACKWARD)
        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun otherButtonTurnsARunningSlideshowAroundAndGivesThePhotoItsFullTime() {
        openMiddleItem(SliderItemType.IMAGE)
        press(R.id.slider_ctrl_slideshow_forward)
        waitSeconds(INTERVAL_SECONDS - 1)

        press(R.id.slider_ctrl_slideshow_backward)
        waitSeconds(INTERVAL_SECONDS - 1)
        assertThat(pager.currentItem).isEqualTo(MIDDLE)

        waitSeconds(1)
        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun sameButtonStopsTheSlideshow() {
        openMiddleItem(SliderItemType.IMAGE)
        press(R.id.slider_ctrl_slideshow_backward)

        press(R.id.slider_ctrl_slideshow_backward)
        waitSeconds(INTERVAL_SECONDS)

        assertThat(controller.runningDirection).isNull()
        assertThat(pager.currentItem).isEqualTo(MIDDLE)
    }

    @Test
    fun pausedSlideshowResumesInTheDirectionItWasGoing() {
        openMiddleItem(SliderItemType.IMAGE)
        press(R.id.slider_ctrl_slideshow_backward)

        controller.toggleSlideshow(showPlayIndicator = false)
        controller.toggleSlideshow(showPlayIndicator = false)

        assertThat(controller.runningDirection).isEqualTo(SlideshowDirection.BACKWARD)
    }

    @Test
    fun startingOnAPausedVideoResumesItAndMovesBackOnlyWhenItEnds() {
        val player = mock<ExoPlayer> { on { playbackState } doReturn Player.STATE_READY }
        openMiddleItem(SliderItemType.VIDEO, player)

        press(R.id.slider_ctrl_slideshow_backward)
        verify(player).play()
        assertThat(pager.currentItem).isEqualTo(MIDDLE)

        controller.onPlaybackStateChanged(Player.STATE_ENDED)
        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun startingOnAVideoThatIsOverMovesOnStraightAway() {
        val player = mock<ExoPlayer> { on { playbackState } doReturn Player.STATE_ENDED }
        openMiddleItem(SliderItemType.VIDEO, player)

        press(R.id.slider_ctrl_slideshow_forward)

        assertThat(pager.currentItem).isEqualTo(MIDDLE + 1)
        verify(player, never()).play()
    }

    @Test
    fun startingOnAVideoThatFailedMovesOnStraightAway() {
        val error = mock<androidx.media3.exoplayer.ExoPlaybackException>()
        val player = mock<ExoPlayer> { on { playerError } doReturn error }
        openMiddleItem(SliderItemType.VIDEO, player)

        press(R.id.slider_ctrl_slideshow_backward)

        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun resumingAfterTheVideoEndedMovesOnInTheSameDirection() {
        val player = mock<ExoPlayer> { on { playbackState } doReturn Player.STATE_READY }
        openMiddleItem(SliderItemType.VIDEO, player)
        press(R.id.slider_ctrl_slideshow_backward)

        // What opening and closing Details does; the video plays on in between.
        controller.toggleSlideshow(showPlayIndicator = false)
        whenever(player.playbackState).thenReturn(Player.STATE_ENDED)
        controller.onPlaybackStateChanged(Player.STATE_ENDED)
        assertThat(pager.currentItem).isEqualTo(MIDDLE)
        controller.toggleSlideshow(showPlayIndicator = false)

        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun resumingKeepsAVideoPausedThatTheViewerPaused() {
        val player = mock<ExoPlayer> { on { playbackState } doReturn Player.STATE_READY }
        openMiddleItem(SliderItemType.VIDEO, player)

        controller.toggleSlideshow(showPlayIndicator = false)

        verify(player, never()).play()
        assertThat(pager.currentItem).isEqualTo(MIDDLE)
    }

    @Test
    fun videoThatFailsDuringABackwardSlideshowMovesBack() {
        openMiddleItem(SliderItemType.VIDEO, mock { on { playbackState } doReturn Player.STATE_READY })
        press(R.id.slider_ctrl_slideshow_backward)

        controller.onPlayerError(PlaybackException("broken", null, PlaybackException.ERROR_CODE_UNSPECIFIED))

        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun skippingByHandCancelsTheTimeLeftForTheCurrentPhoto() {
        openMiddleItem(SliderItemType.IMAGE)
        press(R.id.slider_ctrl_slideshow_forward)

        press(R.id.slider_ctrl_prev)
        waitSeconds(INTERVAL_SECONDS)

        // Only a newly settled slide starts a new timer, and this pager has no listener that does so.
        assertThat(pager.currentItem).isEqualTo(MIDDLE - 1)
    }

    @Test
    fun runningSideSaysThatItStopsTheSlideshow() {
        openMiddleItem(SliderItemType.IMAGE)
        assertThat(description(R.id.slider_ctrl_slideshow_backward)).isEqualTo("Play slideshow backward")

        press(R.id.slider_ctrl_slideshow_backward)

        assertThat(description(R.id.slider_ctrl_slideshow_backward)).isEqualTo("Stop slideshow")
        assertThat(description(R.id.slider_ctrl_slideshow_forward)).isEqualTo("Play slideshow forward")
    }

    @Test
    fun focusStartsOnTheSlideshowForAPhotoAndOnPlayForAVideo() {
        openMiddleItem(SliderItemType.IMAGE)
        assertThat(focusedId()).isEqualTo(R.id.slider_ctrl_slideshow_forward)
        assertThat(view(R.id.slider_ctrl_play_pause).isShown).isFalse()

        press(R.id.slider_ctrl_slideshow_backward)
        plugin.hideControls()
        plugin.showControls()
        assertThat(focusedId()).isEqualTo(R.id.slider_ctrl_slideshow_backward)

        plugin.hideControls()
        controller.configureController(item(SliderItemType.VIDEO), MIDDLE)
        plugin.showControls()
        assertThat(focusedId()).isEqualTo(R.id.slider_ctrl_play_pause)
    }

    @Test
    fun focusMovesToTheSlideshowWhenAPhotoFollowsAVideo() {
        openMiddleItem(SliderItemType.VIDEO, mock { on { playbackState } doReturn Player.STATE_READY })
        press(R.id.slider_ctrl_slideshow_backward)
        view(R.id.slider_ctrl_mute).requestFocus()

        controller.configureController(item(SliderItemType.IMAGE), MIDDLE - 1)

        assertThat(focusedId()).isEqualTo(R.id.slider_ctrl_slideshow_backward)
    }

    private fun openMiddleItem(type: SliderItemType, player: ExoPlayer? = null) {
        root.addView(pager)
        controller = MediaSliderController(activity, Handler(Looper.getMainLooper()), pager, View(activity), root)
        val items = List(3) { item(type) }
        val config = MediaSliderConfiguration(
            items = items,
            playback = PlaybackConfig(interval = INTERVAL_SECONDS, autoHideControlsMs = 60_000L),
            effects = EffectsConfig(enableSlideAnimation = false),
            viewPlugins = listOf(plugin),
            controllerPlugins = listOf(plugin),
            keyEventPlugins = listOf(plugin),
        )
        pager.currentItem = MIDDLE
        controller.initialize(config)
        controller.setCurrentPlayer(player)
        plugin.attachView(root)
        plugin.onLoadConfig(
            SliderViewPluginContext(activity, root, controller, CoroutineScope(Job())) { items[MIDDLE] },
            config,
        )
        controller.configureController(items[MIDDLE], MIDDLE)
        plugin.showControls()
    }

    private fun item(type: SliderItemType) = SliderItemViewHolder(
        SliderItem(
            id = "asset",
            url = "https://example.com/1",
            type = type,
            orientation = 0,
            metaData = emptyMap(),
            thumbnailUrl = null,
            isPanorama = false,
        ),
    )

    private fun view(id: Int): View = root.findViewById(id)

    private fun press(id: Int) {
        view(id).performClick()
    }

    private fun description(id: Int): String = view(id).contentDescription.toString()

    private fun focusedId(): Int? = root.findFocus()?.id

    private fun waitSeconds(seconds: Int) =
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(seconds.toLong(), TimeUnit.SECONDS)

    private class EmptyPages(private val count: Int) : PagerAdapter() {
        override fun getCount(): Int = count
        override fun isViewFromObject(view: View, any: Any): Boolean = view === any
        override fun instantiateItem(container: ViewGroup, position: Int): Any =
            View(container.context).also(container::addView)
        override fun destroyItem(container: ViewGroup, position: Int, any: Any) = container.removeView(any as View)
    }
}
