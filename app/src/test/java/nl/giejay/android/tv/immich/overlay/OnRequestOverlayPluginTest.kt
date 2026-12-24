package nl.giejay.android.tv.immich.overlay

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.allViews
import androidx.fragment.app.FragmentActivity
import androidx.viewpager.widget.ViewPager
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.PlaybackConfig
import nl.giejay.mediaslider.model.MetaDataProvider
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.plugin.ControlsOverlayCallbacks
import nl.giejay.mediaslider.plugin.ControlsOverlayPlugin
import nl.giejay.mediaslider.plugin.SliderViewPluginContext
import nl.giejay.mediaslider.view.MediaSliderController
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

private const val DATE_TEXT = "Jul 4, 2026"

/** Drives the viewer's real plugin chain with key events, since the order of the plugins matters. */
@RunWith(RobolectricTestRunner::class)
class OnRequestOverlayPluginTest {

    private val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
    private val root = ConstraintLayout(activity).also { activity.setContentView(it) }
    private val handler = Handler(Looper.getMainLooper())
    private val controller = MediaSliderController(activity, handler, ViewPager(activity), View(activity), root)
    private lateinit var config: MediaSliderConfiguration
    private lateinit var pluginContext: SliderViewPluginContext

    @Test
    fun overlayStaysHiddenUntilTheControlsOpen() {
        openPhoto(overlayOnRequest = true)
        assertThat(isDateShown()).isFalse()

        press(KeyEvent.KEYCODE_DPAD_CENTER)

        assertThat(controller.isControllerVisible).isTrue()
        assertThat(isDateShown()).isTrue()
    }

    @Test
    fun backClosesTheControlsThenTheOverlayThenTheViewer() {
        openPhoto(overlayOnRequest = true)
        press(KeyEvent.KEYCODE_DPAD_CENTER)

        assertThat(press(KeyEvent.KEYCODE_BACK)).isTrue()
        assertThat(controller.isControllerVisible).isFalse()
        assertThat(isDateShown()).isTrue()

        assertThat(press(KeyEvent.KEYCODE_BACK)).isTrue()
        assertThat(isDateShown()).isFalse()

        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    @Test
    fun backLeavesTheViewerWhenTheOverlayWasNeverRequested() {
        openPhoto(overlayOnRequest = true)

        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    @Test
    fun backIsNotSpentOnAnOverlayWithoutFields() {
        openPhoto(overlayOnRequest = true, overlay = OverlayLayout(zones = emptyMap()))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_BACK)

        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    @Test
    fun backIsNotSpentOnAnOverlayWhoseFieldsAreBlankForThisPhoto() {
        openPhoto(overlayOnRequest = true, metaData = emptyMap())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_BACK)

        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    @Test
    fun backStillHidesTheOverlayWhileTheNextPhotoSlidesIn() {
        openPhoto(overlayOnRequest = true)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_BACK)

        // The text is cleared here and comes back once the photo has settled.
        config.viewPlugins.forEach { it.onPageSelected(pluginContext, 0) }

        assertThat(press(KeyEvent.KEYCODE_BACK)).isTrue()
        settlePhoto()
        assertThat(isDateShown()).isFalse()
    }

    @Test
    fun holdingBackCountsAsOnePress() {
        openPhoto(overlayOnRequest = true)
        press(KeyEvent.KEYCODE_DPAD_CENTER)

        press(KeyEvent.KEYCODE_BACK, repeats = 3)
        assertThat(controller.isControllerVisible).isFalse()
        assertThat(isDateShown()).isTrue()

        press(KeyEvent.KEYCODE_BACK, repeats = 3)
        assertThat(isDateShown()).isFalse()

        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    @Test
    fun overlayIsAlwaysShownAndBackLeavesTheViewerWhenTheSettingIsOff() {
        openPhoto(overlayOnRequest = false)
        assertThat(isDateShown()).isTrue()

        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertThat(press(KeyEvent.KEYCODE_BACK)).isTrue()

        assertThat(isDateShown()).isTrue()
        assertThat(press(KeyEvent.KEYCODE_BACK)).isFalse()
    }

    private fun openPhoto(
        overlayOnRequest: Boolean,
        overlay: OverlayLayout = OverlayLayout(
            zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))),
        ),
        metaData: Map<MetaDataType, MetaDataProvider> = mapOf(MetaDataType.DATE to StaticMetaDataProvider(DATE_TEXT)),
    ) {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val base = PreferenceManager.createEnabledSliderPlugins(scope, mock(), overlayOnRequest)
        val controls = ControlsOverlayPlugin(ControlsOverlayCallbacks())
        val photo = SliderItemViewHolder(
            SliderItem(
                id = "asset-1",
                url = "https://example.com/1.jpg",
                type = SliderItemType.IMAGE,
                orientation = 0,
                metaData = metaData,
                thumbnailUrl = null,
                isPanorama = false,
            ),
        )
        config = MediaSliderConfiguration(
            items = listOf(photo),
            playback = PlaybackConfig(interval = 5),
            overlay = overlay,
            viewPlugins = listOf(controls) + base.viewPlugins,
            controllerPlugins = listOf(controls) + base.controllerPlugins,
            keyEventPlugins = listOf(controls) + base.keyEventPlugins,
        )
        pluginContext = SliderViewPluginContext(activity, root, controller, scope) { photo }
        controller.initialize(config)
        config.viewPlugins.forEach { it.attachView(root) }
        config.viewPlugins.forEach { it.onLoadConfig(pluginContext, config) }
        settlePhoto()
    }

    private fun settlePhoto() {
        config.viewPlugins.forEach { it.onPageSettled(pluginContext, config, config.items[0], 0, handler) }
        ShadowLooper.idleMainLooper()
    }

    /**
     * Presses and releases [keyCode], held long enough for [repeats] extra key-downs. The result is
     * false when the release is left to the screen, which then closes the viewer on Back.
     */
    private fun press(keyCode: Int, repeats: Int = 0): Boolean {
        val downs = (0..repeats).map { controller.dispatch(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, it)) }
        val up = controller.dispatch(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return downs.first() || up
    }

    private fun MediaSliderController.dispatch(event: KeyEvent): Boolean = dispatchKeyEvent(event) { false }

    private fun isDateShown(): Boolean =
        root.allViews.any { it is TextView && it.text.toString() == DATE_TEXT && it.isShown }
}
