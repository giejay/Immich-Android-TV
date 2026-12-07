package nl.giejay.android.tv.immich.slider

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.FragmentActivity
import androidx.viewpager.widget.ViewPager
import com.google.common.truth.Truth.assertThat
import com.zeuskartik.mediaslider.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.PlaybackConfig
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.plugin.ControlsOverlayCallbacks
import nl.giejay.mediaslider.plugin.ControlsOverlayPlugin
import nl.giejay.mediaslider.plugin.SliderViewPluginContext
import nl.giejay.mediaslider.view.MediaSliderController
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class ControlsOverlayPluginTest {

    private lateinit var root: ConstraintLayout
    private lateinit var controller: MediaSliderController
    private lateinit var plugin: ControlsOverlayPlugin
    private lateinit var config: MediaSliderConfiguration

    private val intervalChanges = mutableListOf<Int>()
    private var openDetailsCount = 0

    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        root = ConstraintLayout(activity)
        activity.setContentView(root)
        val pager = ViewPager(activity)
        val playView = View(activity)
        val mainHandler = Handler(Looper.getMainLooper())
        controller = MediaSliderController(activity, mainHandler, pager, playView, root)

        val item = SliderItemViewHolder(
            SliderItem(
                id = "asset-1",
                url = "https://example.com/1.jpg",
                type = SliderItemType.IMAGE,
                orientation = 0,
                metaData = emptyMap(),
                thumbnailUrl = null,
                isPanorama = false,
            ),
        )
        plugin = ControlsOverlayPlugin(
            ControlsOverlayCallbacks(
                allowFavorite = true,
                showProgressBar = true,
                onIntervalChanged = { intervalChanges += it },
                onOpenDetails = { openDetailsCount++ },
            ),
        )
        config = MediaSliderConfiguration(
            items = listOf(item),
            playback = PlaybackConfig(interval = 5, autoHideControlsMs = 5_000L),
            viewPlugins = listOf(plugin),
            controllerPlugins = listOf(plugin),
            keyEventPlugins = listOf(plugin),
        )
        controller.initialize(config)
        val pluginContext = SliderViewPluginContext(activity, root, controller, CoroutineScope(Job())) { item }
        plugin.attachView(root)
        plugin.onLoadConfig(pluginContext, config)
        controller.configureController(item, 0)
    }

    @Test
    fun dpadCenterOpensBarAndBackDownPlusUpHidesAndConsumesBoth() {
        val bar = root.findViewById<View>(R.id.slideshow_controls_bar)
        assertThat(bar.isShown).isFalse()

        val opened = controller.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)) { false }
        assertThat(opened).isTrue()
        assertThat(bar.isShown).isTrue()
        assertThat(controller.isControllerVisible).isTrue()

        val backDown = controller.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)) { false }
        val backUp = controller.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)) { false }
        assertThat(backDown).isTrue()
        assertThat(backUp).isTrue()
        assertThat(bar.isShown).isFalse()
        assertThat(controller.isControllerVisible).isFalse()
    }

    @Test
    fun clickingIntervalCyclesPresetsAndClickingDetailsOpensDetailsSheet() {
        plugin.showControls()

        val intervalBtn = root.findViewById<View>(R.id.slider_ctrl_interval)
        intervalBtn.performClick()
        intervalBtn.performClick()
        assertThat(intervalChanges).containsExactly(8, 10).inOrder()
        assertThat(config.playback.interval).isEqualTo(10)

        root.findViewById<View>(R.id.slider_ctrl_details).performClick()
        assertThat(openDetailsCount).isEqualTo(1)
        assertThat(root.findViewById<View>(R.id.slideshow_controls_bar).isShown).isFalse()
    }

    @Test
    fun autoHideDismissesControlsWhilePlayingAndStaysOpenWhenPaused() {
        val bar = root.findViewById<View>(R.id.slideshow_controls_bar)
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())

        // Paused by default: bar stays open past autoHideControlsMs.
        plugin.showControls()
        assertThat(bar.isShown).isTrue()
        shadowLooper.idleFor(6_000L, TimeUnit.MILLISECONDS)
        assertThat(bar.isShown).isTrue()

        // While playing: bar auto-hides after 5_000 ms.
        controller.toggleSlideshow(showPlayIndicator = false)
        shadowLooper.idleFor(5_000L, TimeUnit.MILLISECONDS)
        assertThat(bar.isShown).isFalse()
    }

    @Test
    fun videoControlsShowProgressRowAndStateChangesKeepPollingActive() {
        val videoItem = SliderItemViewHolder(
            SliderItem(
                id = "video-1",
                url = "https://example.com/1.mp4",
                type = SliderItemType.VIDEO,
                orientation = 0,
                metaData = emptyMap(),
                thumbnailUrl = null,
                isPanorama = false,
            ),
        )
        controller.configureController(videoItem, 0)
        plugin.showControls()

        val seekBar = root.findViewById<View>(R.id.slider_ctrl_seekbar)
        assertThat(seekBar.isShown).isTrue()

        plugin.onVideoStateChanged(isPlaying = false, isMuted = false)
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())
        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)

        plugin.onVideoStateChanged(isPlaying = true, isMuted = false)
        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertThat(root.findViewById<View>(R.id.slideshow_controls_bar).isShown).isTrue()
    }
}
