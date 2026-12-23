package nl.giejay.mediaslider.config

import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.SlidePosition
import nl.giejay.mediaslider.overlay.SliderStyle
import nl.giejay.mediaslider.plugin.SliderControllerPlugin
import nl.giejay.mediaslider.plugin.SliderKeyEventPlugin
import nl.giejay.mediaslider.plugin.SliderViewPlugin
import nl.giejay.mediaslider.util.LoadMore

/**
 * Full configuration for a [nl.giejay.mediaslider.view.MediaSliderView] session.
 *
 * @property totalAssetCount photos and videos in the whole collection, for when [items] only holds
 * the first pages and [loadMore] brings in the rest. Null when unknown.
 */
class MediaSliderConfiguration(
    var playback: PlaybackConfig = PlaybackConfig(),
    val image: ImageConfig = ImageConfig(),
    val effects: EffectsConfig = EffectsConfig(),
    var items: List<SliderItemViewHolder> = emptyList(),
    var loadMore: LoadMore? = null,
    var onAssetSelected: (SliderItemViewHolder) -> Unit = {},
    var overlay: OverlayLayout = OverlayLayout(),
    var sliderStyle: SliderStyle = SliderStyle(),
    var controllerPlugins: List<SliderControllerPlugin> = emptyList(),
    var viewPlugins: List<SliderViewPlugin> = emptyList(),
    var keyEventPlugins: List<SliderKeyEventPlugin> = emptyList(),
    val totalAssetCount: Int? = null,
) {
    val isGradiantOverlayVisible: Boolean
        get() = overlay.hasBottomFields && effects.gradiantOverlay

    /**
     * Where the slide at [slideIndex] sits in the collection. With a [totalAssetCount] this counts
     * assets instead of slides, because two merged portraits share one slide.
     */
    fun positionOf(slideIndex: Int): SlidePosition {
        if (totalAssetCount == null) return SlidePosition(slideIndex, items.size)
        val loadedAssets = items.sumOf { it.assetCount }
        val assetsBeforeSlide = items.take(slideIndex).sumOf { it.assetCount }
        // Without loadMore everything is loaded, and that count is exact. The given total can be off,
        // because it includes items the app leaves out.
        val totalCount = if (loadMore == null) loadedAssets else maxOf(totalAssetCount, loadedAssets)
        return SlidePosition(index = assetsBeforeSlide, totalCount = totalCount)
    }
}
