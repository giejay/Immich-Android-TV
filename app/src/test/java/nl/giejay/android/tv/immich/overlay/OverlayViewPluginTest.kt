package nl.giejay.android.tv.immich.overlay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.plugin.OverlayViewPlugin
import nl.giejay.mediaslider.plugin.SliderViewPluginContext
import nl.giejay.mediaslider.transformations.GlideTransformations
import nl.giejay.mediaslider.view.MediaSliderController
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OverlayViewPluginTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun testHolder(): SliderItemViewHolder = SliderItemViewHolder(
        SliderItem(
            id = "asset-1",
            url = "https://example.com/1.jpg",
            type = SliderItemType.IMAGE,
            orientation = 0,
            metaData = mapOf(MetaDataType.DATE to StaticMetaDataProvider("Jul 4, 2026")),
            thumbnailUrl = "https://example.com/1_thumb.jpg",
            isPanorama = false,
        ),
    )

    private fun testConfig(layout: OverlayLayout): MediaSliderConfiguration = MediaSliderConfiguration(
        startPosition = 0,
        interval = 5,
        isOnlyUseThumbnails = true,
        isVideoSoundEnable = false,
        items = listOf(testHolder()),
        loadMore = null,
        animationSpeedMillis = 0,
        maxCutOffHeight = 20,
        maxCutOffWidth = 20,
        glideTransformation = GlideTransformations.CENTER_INSIDE,
        gradiantOverlay = false,
        enableSlideAnimation = false,
        overlay = layout,
        zoomAndScrollPanorama = false,
        zoomEffectPercent = 50,
        panEffectPercent = 50,
    )

    @Test
    fun onSlideShowStoppedKeepsOverlayHiddenWhenVisibilityIsNever() {
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)

        val neverLayout = OverlayLayout(
            zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))),
            visibility = OverlayVisibility.NEVER,
        )
        val holder = testHolder()
        val config = testConfig(neverLayout)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = mock<MediaSliderController>()
        val pluginContext = SliderViewPluginContext(context, root, controller, scope) { holder }
        val handler = Handler(Looper.getMainLooper())

        plugin.onPageSettled(pluginContext, config, holder, 0, handler)
        plugin.onSlideShowStopped(controller, handler)

        val overlayContainer = root.getChildAt(0)
        assertThat(overlayContainer.visibility).isEqualTo(View.GONE)
    }

    @Test
    fun onSlideshowStartedHidesOverlayWhenVisibilityIsOnPauseAndShowsOnStop() {
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)

        val onPauseLayout = OverlayLayout(
            zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))),
            visibility = OverlayVisibility.ON_PAUSE,
        )
        val holder = testHolder()
        val config = testConfig(onPauseLayout)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = mock<MediaSliderController>()
        whenever(controller.isControllerVisible).thenReturn(false)
        val pluginContext = SliderViewPluginContext(context, root, controller, scope) { holder }
        val handler = Handler(Looper.getMainLooper())

        plugin.onPageSettled(pluginContext, config, holder, 0, handler)
        val overlayContainer = root.getChildAt(0)
        assertThat(overlayContainer.visibility).isEqualTo(View.VISIBLE)

        plugin.onSlideshowStarted(SliderItemType.IMAGE, controller, config, context, handler)
        assertThat(overlayContainer.visibility).isEqualTo(View.GONE)

        plugin.onSlideShowStopped(controller, handler)
        assertThat(overlayContainer.visibility).isEqualTo(View.VISIBLE)
    }
}
