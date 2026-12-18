package nl.giejay.mediaslider.config

import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.SliderStyle
import nl.giejay.mediaslider.plugin.SliderControllerPlugin
import nl.giejay.mediaslider.plugin.SliderKeyEventPlugin
import nl.giejay.mediaslider.plugin.SliderViewPlugin
import nl.giejay.mediaslider.util.LoadMore

/** Full configuration for a [nl.giejay.mediaslider.view.MediaSliderView] session. */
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
) {
    val isGradiantOverlayVisible: Boolean
        get() = overlay.hasBottomFields && effects.gradiantOverlay
}
