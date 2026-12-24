package nl.giejay.mediaslider.plugin

import android.os.Handler
import nl.giejay.mediaslider.config.PlaybackConfig

/** Runs [hide] when the slideshow controls have been on screen for a while without any input. */
internal class ControlsAutoHide(private val handler: Handler, private val hide: () -> Unit) {

    private val hideRunnable = Runnable { hide() }

    /** Starts counting from zero, or stops when the controls should stay on screen. */
    fun restart(playback: PlaybackConfig, isPlaying: Boolean) {
        cancel()
        if (isPlaying || playback.autoHideControlsWhenPaused) {
            handler.postDelayed(hideRunnable, playback.autoHideControlsMs)
        }
    }

    fun cancel() = handler.removeCallbacks(hideRunnable)
}
