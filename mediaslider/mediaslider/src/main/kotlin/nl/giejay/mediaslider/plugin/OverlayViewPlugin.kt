package nl.giejay.mediaslider.plugin

import android.os.Handler
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.overlay.FieldResolvers
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.OverlayZoneRenderer
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.ResolvedOverlayEntry
import nl.giejay.mediaslider.overlay.SlidePosition
import nl.giejay.mediaslider.overlay.forPortraitPair
import nl.giejay.mediaslider.view.MediaSliderController

/**
 * Renders the zone-based [nl.giejay.mediaslider.overlay.OverlayLayout] on top of the active slide.
 * Replaces both `MetadataViewPlugin` and `DateOverlayViewPlugin` (ADR 0002).
 */
class OverlayViewPlugin : SliderViewPlugin, SliderControllerPlugin {

    private var renderer: OverlayZoneRenderer? = null
    private var resolveJob: Job? = null
    private var isPausedOrControllerVisible: Boolean = true
    private var currentItemType: SliderItemType? = null
    private var lastConfig: MediaSliderConfiguration? = null
    private var hasTopContent: Boolean = false

    override fun attachView(rootView: ConstraintLayout) {
        val zoneRenderer = OverlayZoneRenderer(rootView.context)
        renderer = zoneRenderer
        rootView.addView(
            zoneRenderer.container,
            ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    override fun onLoadConfig(context: SliderViewPluginContext, config: MediaSliderConfiguration) {
        lastConfig = config
        isPausedOrControllerVisible = context.controller.isControllerVisible || !context.controller.slideShowPlaying
        val zoneRenderer = renderer ?: return
        updateContainerVisibility(zoneRenderer, config)
        if (!config.overlay.hasAnyFields) {
            hasTopContent = false
            zoneRenderer.clearAll()
            return
        }
        var topHasClock = false
        OverlayZone.entries.forEach { zone ->
            val clockEntries = config.overlay.fieldsIn(zone)
                .filter { it.type == MetaDataType.CLOCK }
                .map { ResolvedOverlayEntry.LiveClock(it) }
            if (clockEntries.isNotEmpty()) {
                zoneRenderer.renderZone(zone, clockEntries, config.overlay, config.sliderStyle)
                if (zone == OverlayZone.TOP_LEFT || zone == OverlayZone.TOP_RIGHT) {
                    topHasClock = true
                }
            }
        }
        hasTopContent = topHasClock
        updateScrims(zoneRenderer, config, hasTopContent)
    }

    override fun onPageSelected(context: SliderViewPluginContext, sliderItemIndex: Int) {
        resolveJob?.cancel()
        renderer?.clearDynamicText()
    }

    override fun onPageSettled(
        context: SliderViewPluginContext,
        config: MediaSliderConfiguration,
        sliderItem: SliderItemViewHolder,
        sliderItemIndex: Int,
        handler: Handler,
    ) {
        currentItemType = sliderItem.type
        lastConfig = config
        val zoneRenderer = renderer ?: return
        val layout = if (sliderItem.hasSecondaryItem()) config.overlay.forPortraitPair() else config.overlay
        updateContainerVisibility(zoneRenderer, config)

        if (!layout.hasAnyFields) {
            hasTopContent = false
            zoneRenderer.clearAll()
            return
        }

        val position = SlidePosition(index = sliderItemIndex, totalCount = config.items.size)
        resolveJob?.cancel()
        resolveJob = context.ioScope.launch {
            val resolvedByZone = OverlayZone.entries.associateWith { zone ->
                val fields = layout.fieldsIn(zone)
                if (fields.isEmpty()) {
                    emptyList()
                } else {
                    val item = FieldResolvers.targetItemForZone(zone, sliderItem)
                    FieldResolvers.resolveZone(fields, item, position)
                }
            }
            withContext(Dispatchers.Main) {
                OverlayZone.entries.forEach { zone ->
                    zoneRenderer.renderZone(
                        zone = zone,
                        entries = resolvedByZone.getValue(zone),
                        layout = layout,
                        style = config.sliderStyle,
                    )
                }
                hasTopContent = resolvedByZone.any { (z, list) ->
                    (z == OverlayZone.TOP_LEFT || z == OverlayZone.TOP_RIGHT) && list.isNotEmpty()
                }
                updateScrims(zoneRenderer, config, hasTopContent)
            }
        }
    }

    override fun onControllerVisibilityChanged(
        isVisible: Boolean,
        rootView: View,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
    ) {
        lastConfig = config
        isPausedOrControllerVisible = isVisible || !controller.slideShowPlaying
        renderer?.let { zoneRenderer ->
            updateContainerVisibility(zoneRenderer, config)
            updateScrims(zoneRenderer, config, hasTopContent = hasTopContent)
        }
    }

    override fun onSlideshowStarted(
        itemType: SliderItemType?,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
        context: android.content.Context,
        handler: Handler,
    ) {
        lastConfig = config
        isPausedOrControllerVisible = controller.isControllerVisible
        renderer?.let { updateContainerVisibility(it, config) }
    }

    override fun onSlideShowStopped(controller: MediaSliderController, handler: Handler) {
        isPausedOrControllerVisible = true
        val zoneRenderer = renderer ?: return
        val config = lastConfig ?: return
        updateContainerVisibility(zoneRenderer, config)
        updateScrims(zoneRenderer, config, hasTopContent = hasTopContent)
    }

    override fun onDestroy(context: SliderViewPluginContext) {
        resolveJob?.cancel()
        resolveJob = null
        renderer?.container?.let { container ->
            (container.parent as? ViewGroup)?.removeView(container)
        }
        renderer = null
    }

    private fun updateContainerVisibility(
        zoneRenderer: OverlayZoneRenderer,
        config: MediaSliderConfiguration,
    ) {
        val visible = when (config.overlay.visibility) {
            OverlayVisibility.ALWAYS -> config.overlay.hasAnyFields
            OverlayVisibility.ON_PAUSE -> config.overlay.hasAnyFields && isPausedOrControllerVisible
            OverlayVisibility.NEVER -> false
        }
        zoneRenderer.container.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun updateScrims(
        zoneRenderer: OverlayZoneRenderer,
        config: MediaSliderConfiguration,
        hasTopContent: Boolean,
    ) {
        val showShadowScrim = config.overlay.readability == Readability.SHADOW
        val bottomVisible = config.isGradiantOverlayVisible &&
            showShadowScrim &&
            !isPausedOrControllerVisible &&
            currentItemType != SliderItemType.VIDEO
        val topVisible = hasTopContent && showShadowScrim && !isPausedOrControllerVisible
        zoneRenderer.setScrimVisible(bottomVisible = bottomVisible, topVisible = topVisible)
    }
}
