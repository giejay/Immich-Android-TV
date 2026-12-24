package nl.giejay.mediaslider.plugin

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.view.MediaSliderController

/**
 * Keeps the photo overlay hidden until the viewer asks for it: opening the media controls shows it,
 * and Back hides it again once the controls are closed (#352).
 *
 * Wraps [overlay] in a layer of its own, so the overlay's own visibility rules keep working inside it.
 * Register it after [ControlsOverlayPlugin], which gets the first Back to close the controls, and
 * before [MediaRemoteControlsKeyEventPlugin], which uses Back to leave a playing slideshow.
 */
class OnRequestOverlayPlugin(
    private val overlay: OverlayViewPlugin,
) : SliderViewPlugin by overlay, SliderControllerPlugin by overlay, SliderKeyEventPlugin {

    private var layer: ConstraintLayout? = null
    private var consumedBackDown = false

    override fun attachView(rootView: ConstraintLayout) {
        val ownLayer = ConstraintLayout(rootView.context).apply { isVisible = false }
        layer = ownLayer
        rootView.addView(
            ownLayer,
            ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        overlay.attachView(ownLayer)
    }

    override fun onControllerVisibilityChanged(
        isVisible: Boolean,
        rootView: View,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
    ) {
        overlay.onControllerVisibilityChanged(isVisible, rootView, controller, config)
        if (isVisible) layer?.isVisible = true
    }

    override fun onKeyDown(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return SliderKeyEventResult.UNHANDLED
        // Holding Back repeats the key-down. Only the first one decides what the press does, so that a
        // press that closes the controls does not hide the overlay as well.
        if (event.repeatCount == 0) {
            consumedBackDown = !state.isControllerVisible && isOverlayShowing()
            if (consumedBackDown) layer?.isVisible = false
        }
        return if (consumedBackDown) SliderKeyEventResult.HANDLED_CONSUME else SliderKeyEventResult.UNHANDLED
    }

    // The release belongs to the press that hid the overlay; passing it on would close the viewer too.
    override fun onKeyUp(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
        if (event.keyCode == KeyEvent.KEYCODE_BACK && consumedBackDown) {
            consumedBackDown = false
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }

    override fun onDestroy(context: SliderViewPluginContext) {
        overlay.onDestroy(context)
        layer?.let { (it.parent as? ViewGroup)?.removeView(it) }
        layer = null
    }

    // Inside the layer the overlay can still be empty: no fields, only blank ones for this photo, or
    // "On pause" while playing. Back must not be spent on hiding something that is not on screen.
    private fun isOverlayShowing(): Boolean = layer?.isVisible == true && overlay.isShowingContent
}
