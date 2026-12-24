package nl.giejay.mediaslider.overlay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItemViewHolder

/** One slide with everything that decides which text its overlay shows. */
internal data class OverlaySlide(
    val item: SliderItemViewHolder,
    val position: SlidePosition,
    val layout: OverlayLayout,
) {
    constructor(config: MediaSliderConfiguration, item: SliderItemViewHolder, index: Int) : this(
        item = item,
        position = config.positionOf(index),
        // Merged portrait pairs split per-photo metadata across left/right zones while keeping
        // slide-level fields like CLOCK in place.
        layout = if (item.hasSecondaryItem()) config.overlay.forPortraitPair() else config.overlay,
    )
}

internal typealias OverlayEntriesByZone = Map<OverlayZone, List<ResolvedOverlayEntry>>

/**
 * Resolves the overlay fields of slides and keeps those of the current slide and its neighbours.
 * Some fields need a server request, so loading the neighbours early lets the next photo and its
 * text appear together, as the pager does for the photo itself.
 *
 * Use from the main thread only.
 */
internal class OverlayEntryLoader {

    private val loads = mutableMapOf<OverlaySlide, Deferred<OverlayEntriesByZone>>()

    fun load(scope: CoroutineScope, slide: OverlaySlide): Deferred<OverlayEntriesByZone> =
        loads.getOrPut(slide) { scope.async { resolve(slide) } }

    /** The entries of [slide], or null while they are not known yet. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun loadedEntries(slide: OverlaySlide): OverlayEntriesByZone? =
        loads[slide]?.takeIf { it.isCompleted && !it.isCancelled }?.getCompleted()

    /** Loads the slides next to [index] and forgets those further away. */
    fun loadNeighbours(scope: CoroutineScope, config: MediaSliderConfiguration, index: Int) {
        val nearby = (index - 1..index + 1).mapNotNull { nearbyIndex ->
            config.items.getOrNull(nearbyIndex)?.let { OverlaySlide(config, it, nearbyIndex) }
        }
        loads.keys.retainAll(nearby.toSet())
        nearby.filter { it.layout.hasAnyFields }.forEach { load(scope, it) }
    }

    private suspend fun resolve(slide: OverlaySlide): OverlayEntriesByZone =
        OverlayZone.entries.associateWith { zone ->
            FieldResolvers.resolveZone(
                fields = slide.layout.fieldsIn(zone),
                item = FieldResolvers.targetItemForZone(zone, slide.item),
                position = slide.position,
            )
        }
}
