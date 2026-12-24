package nl.giejay.mediaslider.plugin

import android.content.Context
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
import nl.giejay.mediaslider.overlay.forPortraitPair
import nl.giejay.mediaslider.view.MediaSliderController

/**
 * Immutable snapshot of the slider state that governs whether the overlay container and its
 * top/bottom shadow scrims should be shown across asynchronous slide and playback callbacks.
 */
private data class OverlayDisplayState(
    // Retained across callbacks because playback events (e.g. onSlideShowStopped) omit config.
    val config: MediaSliderConfiguration? = null,
    // Drives OverlayVisibility.ON_PAUSE and hides shadow scrims while transport controls are open.
    val isPausedOrControllerVisible: Boolean = true,
    // Suppresses the bottom photo scrim on video slides so ExoPlayer controls stay unobstructed.
    val currentItemType: SliderItemType? = null,
    // Enables the top shadow scrim only when TOP_LEFT or TOP_RIGHT actually rendered content.
    val hasTopContent: Boolean = false,
    // False when every field is blank for the photo. Keeps its value while the next photo slides in.
    val hasContent: Boolean = false,
)

/**
 * Renders the zone-based [nl.giejay.mediaslider.overlay.OverlayLayout] on top of the active slide.
 * Replaces both `MetadataViewPlugin` and `DateOverlayViewPlugin` (ADR 0002).
 */
class OverlayViewPlugin : SliderViewPlugin, SliderControllerPlugin {

    private var renderer: OverlayZoneRenderer? = null
    private var resolveJob: Job? = null
    private var displayState = OverlayDisplayState()

    /** Whether the viewer sees any overlay field, or will as soon as the next photo has settled. */
    val isShowingContent: Boolean
        get() = displayState.hasContent && renderer?.container?.visibility == View.VISIBLE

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
        // ON_PAUSE treats either visible controls or paused playback as the "paused" state.
        val isPausedOrVisible =
            context.controller.isControllerVisible || !context.controller.slideShowPlaying
        val zoneRenderer = renderer
        if (zoneRenderer == null) {
            // Remember config/playback state in case onLoadConfig fires before attachView.
            displayState = displayState.copy(
                config = config,
                isPausedOrControllerVisible = isPausedOrVisible,
            )
            return
        }

        if (!config.overlay.hasAnyFields) {
            // Tear down any previously mounted clocks when no fields are active or mode is NEVER.
            zoneRenderer.clearAll()
            applyDisplayState(
                displayState.copy(
                    config = config,
                    isPausedOrControllerVisible = isPausedOrVisible,
                    hasTopContent = false,
                    hasContent = false,
                ),
            )
            return
        }

        // Pre-mount slide-independent live clocks immediately so the clock is visible on the
        // first frame instead of waiting for onPageSettled's async metadata resolution.
        val clockEntriesByZone = OverlayZone.entries
            .associateWith { zone ->
                config.overlay.fieldsIn(zone)
                    .filter { it.type == MetaDataType.CLOCK }
                    .map { ResolvedOverlayEntry.LiveClock(it) }
            }
            .filterValues { it.isNotEmpty() }

        clockEntriesByZone.forEach { (zone, clockEntries) ->
            zoneRenderer.renderZone(zone, clockEntries, config.overlay, config.sliderStyle)
        }
        applyDisplayState(
            displayState.copy(
                config = config,
                isPausedOrControllerVisible = isPausedOrVisible,
                hasTopContent = clockEntriesByZone.keys.any { it.isTopZone() },
                hasContent = clockEntriesByZone.isNotEmpty(),
            ),
        )
    }

    override fun onPageSelected(context: SliderViewPluginContext, sliderItemIndex: Int) {
        resolveJob?.cancel()
        // Clear stale per-slide text immediately when a transition starts; live clocks stay mounted.
        renderer?.clearDynamicText()
    }

    override fun onPageSettled(
        context: SliderViewPluginContext,
        config: MediaSliderConfiguration,
        sliderItem: SliderItemViewHolder,
        sliderItemIndex: Int,
        handler: Handler,
    ) {
        val zoneRenderer = renderer ?: return
        // Merged portrait pairs split per-photo metadata across left/right zones while keeping
        // slide-level fields like CLOCK in place.
        val layout = if (sliderItem.hasSecondaryItem()) {
            config.overlay.forPortraitPair()
        } else {
            config.overlay
        }

        if (!layout.hasAnyFields) {
            // Remove any previously mounted clocks too if the effective layout renders nothing.
            zoneRenderer.clearAll()
            applyDisplayState(
                displayState.copy(
                    config = config,
                    currentItemType = sliderItem.type,
                    hasTopContent = false,
                    hasContent = false,
                ),
            )
            return
        }

        applyDisplayState(
            displayState.copy(
                config = config,
                currentItemType = sliderItem.type,
            ),
        )

        val position = config.positionOf(sliderItemIndex)
        resolveJob?.cancel()
        resolveJob = context.ioScope.launch {
            val resolvedByZone = OverlayZone.entries.associateWith { zone ->
                val fields = layout.fieldsIn(zone)
                if (fields.isEmpty()) {
                    // Skip async metadata provider lookups when no fields are assigned to this zone.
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
                val hasTop = resolvedByZone.any { (zone, entries) ->
                    zone.isTopZone() && entries.isNotEmpty()
                }
                // Copy from the latest displayState so playback/controller changes that arrived
                // while IO resolution was running are preserved.
                applyDisplayState(
                    displayState.copy(
                        config = config,
                        hasTopContent = hasTop,
                        hasContent = resolvedByZone.values.any { it.isNotEmpty() },
                    ),
                )
            }
        }
    }

    override fun onControllerVisibilityChanged(
        isVisible: Boolean,
        rootView: View,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
    ) {
        applyDisplayState(
            displayState.copy(
                config = config,
                isPausedOrControllerVisible = isVisible || !controller.slideShowPlaying,
            ),
        )
    }

    override fun onSlideshowStarted(
        itemType: SliderItemType?,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
        context: Context,
        handler: Handler,
    ) {
        applyDisplayState(
            displayState.copy(
                config = config,
                currentItemType = itemType ?: displayState.currentItemType,
                isPausedOrControllerVisible = controller.isControllerVisible,
            ),
        )
    }

    override fun onSlideShowStopped(controller: MediaSliderController, handler: Handler) {
        applyDisplayState(displayState.copy(isPausedOrControllerVisible = true))
    }

    override fun onDestroy(context: SliderViewPluginContext) {
        resolveJob?.cancel()
        resolveJob = null
        renderer?.container?.let { container ->
            (container.parent as? ViewGroup)?.removeView(container)
        }
        renderer = null
        displayState = OverlayDisplayState()
    }

    private fun applyDisplayState(newState: OverlayDisplayState) {
        displayState = newState
        val zoneRenderer = renderer ?: return
        val config = newState.config ?: return
        zoneRenderer.container.visibility =
            if (shouldShowContainer(config, newState)) View.VISIBLE else View.GONE
        updateScrims(zoneRenderer, config, newState)
    }

    private fun shouldShowContainer(
        config: MediaSliderConfiguration,
        state: OverlayDisplayState,
    ): Boolean = when (config.overlay.visibility) {
        // Keep the full-screen overlay layer GONE when zero fields are configured even in ALWAYS/ON_PAUSE.
        OverlayVisibility.ALWAYS -> config.overlay.hasAnyFields
        OverlayVisibility.ON_PAUSE -> config.overlay.hasAnyFields && state.isPausedOrControllerVisible
        OverlayVisibility.NEVER -> false
    }

    private fun updateScrims(
        zoneRenderer: OverlayZoneRenderer,
        config: MediaSliderConfiguration,
        state: OverlayDisplayState,
    ) {
        // GLASS wraps each zone in its own pill and NONE uses no backdrop, so edge-to-edge gradient
        // scrims only apply to SHADOW mode — and hide during controls/pause or video playback.
        val showShadowScrim = config.overlay.readability == Readability.SHADOW
        val bottomVisible = config.isGradiantOverlayVisible &&
            showShadowScrim &&
            !state.isPausedOrControllerVisible &&
            state.currentItemType != SliderItemType.VIDEO
        val topVisible = state.hasTopContent && showShadowScrim && !state.isPausedOrControllerVisible
        zoneRenderer.setScrimVisible(bottomVisible = bottomVisible, topVisible = topVisible)
    }
}

private fun OverlayZone.isTopZone(): Boolean =
    this == OverlayZone.TOP_LEFT || this == OverlayZone.TOP_RIGHT
