package nl.giejay.mediaslider.plugin

import android.content.Context
import android.os.Handler
import android.view.KeyEvent
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import kotlinx.coroutines.CoroutineScope
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.view.MediaSliderController

enum class SliderKeyEventResult {
    UNHANDLED,
    HANDLED_CONTINUE,
    HANDLED_CONSUME,
    DISPATCH_TO_SUPER,
}

data class SliderKeyEventState(
    val isControllerVisible: Boolean,
    val isSlideshowPlaying: Boolean,
    val currentItemType: SliderItemType?,
    val controller: MediaSliderController,
    val config: MediaSliderConfiguration,
)

interface SliderKeyEventPlugin {
    fun onKeyDown(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
        SliderKeyEventResult.UNHANDLED

    /** Called for [KeyEvent.ACTION_UP]. Needed for tap-vs-hold seek and similar gestures. */
    fun onKeyUp(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
        SliderKeyEventResult.UNHANDLED
}

data class SliderViewPluginContext(
    val context: Context,
    val rootView: ConstraintLayout,
    val controller: MediaSliderController,
    val ioScope: CoroutineScope,
    val currentItemProvider: () -> SliderItemViewHolder,
)

/**
 * Plugin that mounts and updates custom views in the slider's plugin layer (ADR 0002).
 * Implementations keep per-session state and view references as private fields.
 */
interface SliderViewPlugin {
    fun attachView(rootView: ConstraintLayout) {}
    fun onLoadConfig(context: SliderViewPluginContext, config: MediaSliderConfiguration) {}
    fun onPageSettled(
        context: SliderViewPluginContext,
        config: MediaSliderConfiguration,
        sliderItem: SliderItemViewHolder,
        sliderItemIndex: Int,
        handler: Handler,
    ) {
    }

    fun onPageSelected(context: SliderViewPluginContext, sliderItemIndex: Int) {}
    fun onDestroy(context: SliderViewPluginContext) {}
}

data class ControllerPluginContext(
    val context: Context,
    val rootView: View,
    val config: MediaSliderConfiguration,
    val sliderItem: SliderItemViewHolder,
    val sliderItemIndex: Int,
    val isVideo: Boolean,
    val hasSecondaryItem: Boolean,
    val controller: MediaSliderController,
)

interface SliderControllerPlugin {
    fun onConfigureController(context: ControllerPluginContext) {}
    fun onControllerVisibilityChanged(
        isVisible: Boolean,
        rootView: View,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
    ) {
    }

    fun onVideoStateChanged(isPlaying: Boolean, isMuted: Boolean) {}

    fun onAssetTimerStarted(
        intervalMs: Long,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
        context: Context,
        handler: Handler,
    ) {
    }

    fun onSlideshowStarted(
        itemType: SliderItemType?,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
        context: Context,
        handler: Handler,
    ) {
    }

    fun onSlideShowStopped(controller: MediaSliderController, handler: Handler) {}
    fun onDestroy(controller: MediaSliderController) {}
}
