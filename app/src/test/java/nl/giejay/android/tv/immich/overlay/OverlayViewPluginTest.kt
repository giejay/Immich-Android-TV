package nl.giejay.android.tv.immich.overlay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.OverlayZoneRenderer
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.ResolvedOverlayEntry
import nl.giejay.mediaslider.plugin.OverlayViewPlugin
import nl.giejay.mediaslider.plugin.SliderViewPluginContext
import nl.giejay.mediaslider.view.MediaSliderController
import nl.giejay.mediaslider.view.SafeTextClock
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

private val DATE_LAYOUT = OverlayLayout(
    zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.DATE, FieldSize.MEDIUM))),
)

@RunWith(RobolectricTestRunner::class)
class OverlayViewPluginTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun testHolder(
        id: String = "asset-1",
        date: String = "Jul 4, 2026",
        city: String = "Amsterdam",
    ): SliderItemViewHolder = SliderItemViewHolder(
        SliderItem(
            id = id,
            url = "https://example.com/$id.jpg",
            type = SliderItemType.IMAGE,
            orientation = 0,
            metaData = mapOf(
                MetaDataType.DATE to StaticMetaDataProvider(date),
                MetaDataType.CITY to StaticMetaDataProvider(city),
            ),
            thumbnailUrl = "https://example.com/${id}_thumb.jpg",
            isPanorama = false,
        ),
    )

    private fun holderWithDate(id: String, date: suspend () -> String?): SliderItemViewHolder =
        SliderItemViewHolder(
            SliderItem(
                id = id,
                url = "https://example.com/$id.jpg",
                type = SliderItemType.IMAGE,
                orientation = 0,
                metaData = mapOf(
                    MetaDataType.DATE to object : MetaDataProvider {
                        override suspend fun getValue(): String? = date()
                    },
                ),
                thumbnailUrl = null,
                isPanorama = false,
            ),
        )

    private fun testConfig(
        layout: OverlayLayout,
        items: List<SliderItemViewHolder> = listOf(testHolder()),
    ): MediaSliderConfiguration = MediaSliderConfiguration(
        playback = PlaybackConfig(interval = 5, isVideoSoundEnable = false),
        items = items,
        overlay = layout,
    )

    private fun textsIn(root: ViewGroup): List<String> =
        root.descendants.filterIsInstance<TextView>().map { it.text.toString() }.toList()

    private fun findAllClocks(root: ViewGroup): List<SafeTextClock> {
        val clocks = mutableListOf<SafeTextClock>()
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            when (child) {
                is SafeTextClock -> clocks += child
                is ViewGroup -> clocks += findAllClocks(child)
            }
        }
        return clocks
    }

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

    @Test
    fun onPageSelectedKeepsClockVisibleWhileClearingPerSlideMetadata() {
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)

        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.CLOCK, FieldSize.LARGE)),
                OverlayZone.BOTTOM_RIGHT to listOf(
                    OverlayField(MetaDataType.DATE, FieldSize.MEDIUM),
                    OverlayField(MetaDataType.CLOCK, FieldSize.SMALL),
                ),
                OverlayZone.BOTTOM_LEFT to listOf(OverlayField(MetaDataType.CITY, FieldSize.MEDIUM)),
            ),
            visibility = OverlayVisibility.ALWAYS,
            readability = Readability.GLASS,
        )
        val slide0 = testHolder(id = "asset-1", date = "Jul 4, 2026", city = "Amsterdam")
        // Slow to load, so the transition starts before its text is known.
        val slide1Date = CompletableDeferred<String?>()
        val slide1 = holderWithDate("asset-2") { slide1Date.await() }
        val config = testConfig(layout, listOf(slide0, slide1))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = mock<MediaSliderController>()
        val pluginContext = SliderViewPluginContext(context, root, controller, scope) { slide0 }
        val handler = Handler(Looper.getMainLooper())

        plugin.onLoadConfig(pluginContext, config)
        plugin.onPageSettled(pluginContext, config, slide0, 0, handler)
        ShadowLooper.idleMainLooper()

        val overlayContainer = root.getChildAt(0) as ViewGroup
        val clocksAfterSlide0 = findAllClocks(overlayContainer)
        assertThat(clocksAfterSlide0).hasSize(2)
        val topLeftZone = clocksAfterSlide0[0].parent as LinearLayout
        val bottomRightZone = clocksAfterSlide0[1].parent as LinearLayout
        assertThat(bottomRightZone.childCount).isEqualTo(2)

        // Start transitioning to slide 1: dynamic text clears, but live clocks remain visible.
        plugin.onPageSelected(pluginContext, 1)

        assertThat(overlayContainer.visibility).isEqualTo(View.VISIBLE)
        assertThat(topLeftZone.visibility).isEqualTo(View.VISIBLE)
        assertThat(topLeftZone.background).isNotNull()
        assertThat(topLeftZone.childCount).isEqualTo(1)
        assertThat(topLeftZone.getChildAt(0)).isSameInstanceAs(clocksAfterSlide0[0])

        assertThat(bottomRightZone.visibility).isEqualTo(View.VISIBLE)
        assertThat(bottomRightZone.background).isNotNull()
        assertThat(bottomRightZone.childCount).isEqualTo(1)
        assertThat(bottomRightZone.getChildAt(0)).isSameInstanceAs(clocksAfterSlide0[1])
        assertThat((clocksAfterSlide0[1].layoutParams as LinearLayout.LayoutParams).topMargin).isEqualTo(0)

        // Slide 1 settles: clocks are reused in place and new metadata renders around them.
        plugin.onPageSettled(pluginContext, config, slide1, 1, handler)
        slide1Date.complete("Aug 8, 2026")
        ShadowLooper.idleMainLooper()

        assertThat(topLeftZone.getChildAt(0)).isSameInstanceAs(clocksAfterSlide0[0])
        assertThat(bottomRightZone.childCount).isEqualTo(2)
        assertThat((bottomRightZone.getChildAt(0) as TextView).text.toString()).isEqualTo("Aug 8, 2026")
        assertThat(bottomRightZone.getChildAt(1)).isSameInstanceAs(clocksAfterSlide0[1])
        assertThat((clocksAfterSlide0[1].layoutParams as LinearLayout.LayoutParams).topMargin).isGreaterThan(0)
    }

    @Test
    fun showsTheTextOfTheNextPhotoAsSoonAsItStartsToSlideIn() {
        val loaded = mutableListOf<String>()
        val slides = List(4) { index ->
            holderWithDate("asset-$index") {
                loaded += "asset-$index"
                "Date $index"
            }
        }
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)
        val config = testConfig(DATE_LAYOUT, slides)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val pluginContext = SliderViewPluginContext(context, root, mock(), scope) { slides[0] }
        val handler = Handler(Looper.getMainLooper())

        plugin.onLoadConfig(pluginContext, config)
        plugin.onPageSettled(pluginContext, config, slides[0], 0, handler)
        ShadowLooper.idleMainLooper()
        assertThat(textsIn(root)).containsExactly("Date 0")
        assertThat(loaded).containsExactly("asset-0", "asset-1").inOrder()

        plugin.onPageSelected(pluginContext, 1)
        assertThat(textsIn(root)).containsExactly("Date 1")

        plugin.onPageSettled(pluginContext, config, slides[1], 1, handler)
        ShadowLooper.idleMainLooper()
        assertThat(textsIn(root)).containsExactly("Date 1")
        // Each photo is loaded once: asset-0 is still known and asset-2 is next.
        assertThat(loaded).containsExactly("asset-0", "asset-1", "asset-2").inOrder()

        plugin.onPageSelected(pluginContext, 0)
        assertThat(textsIn(root)).containsExactly("Date 0")
    }

    @Test
    fun neverShowsTheTextOfThePreviousPhotoWhenTheNextOneLoadsSlowly() {
        val slowDate = CompletableDeferred<String?>()
        val slides = listOf(holderWithDate("fast") { "Fast" }, holderWithDate("slow") { slowDate.await() })
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)
        val config = testConfig(DATE_LAYOUT, slides)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val pluginContext = SliderViewPluginContext(context, root, mock(), scope) { slides[0] }
        val handler = Handler(Looper.getMainLooper())

        plugin.onPageSettled(pluginContext, config, slides[0], 0, handler)
        ShadowLooper.idleMainLooper()
        plugin.onPageSelected(pluginContext, 1)
        plugin.onPageSettled(pluginContext, config, slides[1], 1, handler)
        ShadowLooper.idleMainLooper()
        assertThat(textsIn(root)).isEmpty()

        slowDate.complete("Slow")
        ShadowLooper.idleMainLooper()
        assertThat(textsIn(root)).containsExactly("Slow")
    }

    @Test
    fun onLoadConfigMountsClockBeforeFirstPageSettles() {
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)

        val layout = OverlayLayout(
            zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.CLOCK, FieldSize.LARGE))),
            visibility = OverlayVisibility.ALWAYS,
        )
        val holder = testHolder()
        val config = testConfig(layout, listOf(holder))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = mock<MediaSliderController>()
        val pluginContext = SliderViewPluginContext(context, root, controller, scope) { holder }

        plugin.onLoadConfig(pluginContext, config)

        val overlayContainer = root.getChildAt(0) as ViewGroup
        assertThat(overlayContainer.visibility).isEqualTo(View.VISIBLE)
        val clocks = findAllClocks(overlayContainer)
        assertThat(clocks).hasSize(1)
        assertThat((clocks[0].parent as View).visibility).isEqualTo(View.VISIBLE)
    }

    @Test
    fun emptyLayoutRemovesMountedClockOnPageSettled() {
        val root = ConstraintLayout(context)
        val plugin = OverlayViewPlugin()
        plugin.attachView(root)

        val clockLayout = OverlayLayout(
            zones = mapOf(OverlayZone.TOP_LEFT to listOf(OverlayField(MetaDataType.CLOCK, FieldSize.LARGE))),
            visibility = OverlayVisibility.ALWAYS,
        )
        val holder = testHolder()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = mock<MediaSliderController>()
        val pluginContext = SliderViewPluginContext(context, root, controller, scope) { holder }
        val handler = Handler(Looper.getMainLooper())

        plugin.onLoadConfig(pluginContext, testConfig(clockLayout, listOf(holder)))
        val overlayContainer = root.getChildAt(0) as ViewGroup
        assertThat(findAllClocks(overlayContainer)).hasSize(1)

        val emptyConfig = testConfig(OverlayLayout(zones = emptyMap()), listOf(holder))
        plugin.onPageSettled(pluginContext, emptyConfig, holder, 0, handler)
        assertThat(findAllClocks(overlayContainer)).isEmpty()
    }

    @Test
    fun rendererKeepsClockAndHidesClocklessZoneOnClearDynamicText() {
        val renderer = OverlayZoneRenderer(context)
        val clockField = OverlayField(MetaDataType.CLOCK, FieldSize.LARGE)
        val cityField = OverlayField(MetaDataType.CITY, FieldSize.MEDIUM)
        val layout = OverlayLayout(
            zones = mapOf(
                OverlayZone.TOP_LEFT to listOf(clockField),
                OverlayZone.BOTTOM_LEFT to listOf(cityField),
            ),
            readability = Readability.GLASS,
        )

        renderer.renderZone(OverlayZone.TOP_LEFT, listOf(ResolvedOverlayEntry.LiveClock(clockField)), layout)
        renderer.renderZone(
            OverlayZone.BOTTOM_LEFT,
            listOf(ResolvedOverlayEntry.TextValue(cityField, "Utrecht")),
            layout,
        )
        val clock = renderer.zoneView(OverlayZone.TOP_LEFT).getChildAt(0) as SafeTextClock

        renderer.clearDynamicText()

        val topLeft = renderer.zoneView(OverlayZone.TOP_LEFT)
        val bottomLeft = renderer.zoneView(OverlayZone.BOTTOM_LEFT)
        assertThat(topLeft.visibility).isEqualTo(View.VISIBLE)
        assertThat(topLeft.getChildAt(0)).isSameInstanceAs(clock)
        assertThat(bottomLeft.visibility).isEqualTo(View.GONE)
        assertThat(bottomLeft.childCount).isEqualTo(0)
        assertThat(bottomLeft.background).isNull()
    }
}
