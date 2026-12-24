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
    fun autoHideAlsoDismissesPausedControlsWhenAskedAndEveryKeyRestartsIt() {
        val bar = root.findViewById<View>(R.id.slideshow_controls_bar)
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())
        config.playback = config.playback.copy(autoHideControlsMs = 3_000L, autoHideControlsWhenPaused = true)

        plugin.showControls()
        shadowLooper.idleFor(2_000L, TimeUnit.MILLISECONDS)
        dispatchKey(controller, KeyEvent.KEYCODE_DPAD_RIGHT)
        shadowLooper.idleFor(2_000L, TimeUnit.MILLISECONDS)
        assertThat(bar.isShown).isTrue()

        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertThat(bar.isShown).isFalse()
        assertThat(controller.isControllerVisible).isFalse()
    }

    @Test
    fun pausingTheSlideshowStillHidesTheControlsWhenAsked() {
        val bar = root.findViewById<View>(R.id.slideshow_controls_bar)
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())
        config.playback = config.playback.copy(autoHideControlsMs = 3_000L, autoHideControlsWhenPaused = true)
        controller.toggleSlideshow(showPlayIndicator = false)
        plugin.showControls()

        controller.toggleSlideshow(showPlayIndicator = false)
        shadowLooper.idleFor(3_000L, TimeUnit.MILLISECONDS)

        assertThat(bar.isShown).isFalse()
    }

    @Test
    fun nextVideoAndLoadingMoreItemsDoNotRestartTheAutoHideCount() {
        val bar = root.findViewById<View>(R.id.slideshow_controls_bar)
        val shadowLooper = Shadows.shadowOf(Looper.getMainLooper())
        config.playback = config.playback.copy(autoHideControlsMs = 3_000L, autoHideControlsWhenPaused = true)
        plugin.showControls()

        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)
        controller.configureController(videoItem(), 1)
        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)
        controller.cancelNextAssetTimer()
        assertThat(bar.isShown).isTrue()

        shadowLooper.idleFor(1_000L, TimeUnit.MILLISECONDS)
        assertThat(bar.isShown).isFalse()
    }

    @Test
    fun videoControlsShowProgressRowAndStateChangesKeepPollingActive() {
        val videoItem = videoItem()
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

    @Test
    fun screensaverModeLeavesCenterUnhandledAndTogglesControlsOnUpDownForImages() {
        val (screensaverRoot, screensaverController) = setupWithCallbacks(
            ControlsOverlayCallbacks(
                allowFavorite = true,
                allowDetails = false,
                allowOverlayEditor = false,
                showProgressBar = false,
                openOnCenterKey = false,
                toggleOnUpDown = true,
            ),
        )
        val bar = screensaverRoot.findViewById<View>(R.id.slideshow_controls_bar)
        assertThat(bar.isShown).isFalse()

        // Center/Enter must remain unhandled so ScreenSaverService/Preview can exit.
        val centerHandled = screensaverController.dispatchKeyEvent(
            KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER),
        ) { false }
        assertThat(centerHandled).isFalse()
        assertThat(bar.isShown).isFalse()

        // DPAD_UP opens controls and hides details/overlay editor buttons.
        assertThat(
            screensaverController.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) { false },
        ).isTrue()
        assertThat(bar.isShown).isTrue()
        assertThat(screensaverRoot.findViewById<View>(R.id.slider_ctrl_details).visibility).isEqualTo(View.GONE)
        assertThat(screensaverRoot.findViewById<View>(R.id.slider_ctrl_overlay).visibility).isEqualTo(View.GONE)

        // Pressing DPAD_UP again on a photo closes controls; DPAD_DOWN toggles them back open and closed.
        assertThat(
            screensaverController.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) { false },
        ).isTrue()
        assertThat(bar.isShown).isFalse()

        assertThat(dispatchKey(screensaverController, KeyEvent.KEYCODE_DPAD_DOWN)).isTrue()
        assertThat(bar.isShown).isTrue()

        assertThat(dispatchKey(screensaverController, KeyEvent.KEYCODE_DPAD_DOWN)).isTrue()
        assertThat(bar.isShown).isFalse()
    }

    @Test
    fun screensaverModeOnVideoAllowsUpToSeekBarAndHideAtEdges() {
        val videoItem = videoItem()
        val (screensaverRoot, screensaverController) = setupWithCallbacks(
            ControlsOverlayCallbacks(
                allowFavorite = true,
                allowDetails = false,
                allowOverlayEditor = false,
                showProgressBar = false,
                openOnCenterKey = false,
                toggleOnUpDown = true,
            ),
            item = videoItem,
        )
        val bar = screensaverRoot.findViewById<View>(R.id.slideshow_controls_bar)
        val seekBar = screensaverRoot.findViewById<View>(R.id.slider_ctrl_seekbar)

        assertThat(dispatchKey(screensaverController, KeyEvent.KEYCODE_DPAD_DOWN)).isTrue()
        assertThat(bar.isShown).isTrue()

        // Pressing Up from the button row delegates to super so focus can move up to the seek bar.
        var superCalled = false
        val upFromButtons = screensaverController.dispatchKeyEvent(
            KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP),
        ) {
            superCalled = true
            true
        }
        assertThat(upFromButtons).isTrue()
        assertThat(superCalled).isTrue()
        assertThat(bar.isShown).isTrue()

        // Pressing Down from the button row closes the controls bar.
        assertThat(dispatchKey(screensaverController, KeyEvent.KEYCODE_DPAD_DOWN)).isTrue()
        assertThat(bar.isShown).isFalse()

        // Re-open, focus seekBar, and press Up: hides the controls bar.
        assertThat(
            screensaverController.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) { false },
        ).isTrue()
        assertThat(bar.isShown).isTrue()
        seekBar.requestFocus()
        assertThat(seekBar.hasFocus()).isTrue()

        assertThat(
            screensaverController.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) { false },
        ).isTrue()
        assertThat(bar.isShown).isFalse()
    }

    private fun setupWithCallbacks(
        callbacks: ControlsOverlayCallbacks,
        item: SliderItemViewHolder = SliderItemViewHolder(
            SliderItem(
                id = "asset-1",
                url = "https://example.com/1.jpg",
                type = SliderItemType.IMAGE,
                orientation = 0,
                metaData = emptyMap(),
                thumbnailUrl = null,
                isPanorama = false,
            ),
        ),
    ): Pair<ConstraintLayout, MediaSliderController> {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val testRoot = ConstraintLayout(activity)
        activity.setContentView(testRoot)
        val testController = MediaSliderController(
            activity,
            Handler(Looper.getMainLooper()),
            ViewPager(activity),
            View(activity),
            testRoot,
        )
        val testPlugin = ControlsOverlayPlugin(callbacks)
        val testConfig = MediaSliderConfiguration(
            items = listOf(item),
            playback = PlaybackConfig(interval = 5, autoHideControlsMs = 5_000L),
            viewPlugins = listOf(testPlugin),
            controllerPlugins = listOf(testPlugin),
            keyEventPlugins = listOf(testPlugin),
        )
        testController.initialize(testConfig)
        val pluginContext = SliderViewPluginContext(activity, testRoot, testController, CoroutineScope(Job())) { item }
        testPlugin.attachView(testRoot)
        testPlugin.onLoadConfig(pluginContext, testConfig)
        testController.configureController(item, 0)
        return testRoot to testController
    }

    private fun videoItem(): SliderItemViewHolder = SliderItemViewHolder(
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

    private fun dispatchKey(targetController: MediaSliderController, keyCode: Int): Boolean =
        targetController.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode)) { false }
}
