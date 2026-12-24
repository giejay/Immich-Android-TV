package nl.giejay.mediaslider.plugin

import android.os.Handler
import nl.giejay.mediaslider.config.PlaybackConfig

/** Runs [hide] when the slideshow controls have been on screen for a while without any input. */
internal class ControlsAutoHide(private val handler: Handler, private val hide: () -> Unit) {

    private val hideRunnable = Runnable { hide() }
    private var isCounting = false

    /** Counts from zero again, because the viewer did something. */
    fun restart(playback: PlaybackConfig, isPlaying: Boolean) {
        cancel()
        update(playback, isPlaying)
    }

    /**
     * Starts or stops counting after a change in playback. A count that is already running goes on:
     * otherwise every next video would start it again and the controls would never hide.
     */
    fun update(playback: PlaybackConfig, isPlaying: Boolean) {
        if (!isPlaying && !playback.autoHideControlsWhenPaused) {
            cancel()
        } else if (!isCounting) {
            isCounting = true
            handler.postDelayed(hideRunnable, playback.autoHideControlsMs)
        }
    }

    fun cancel() {
        isCounting = false
        handler.removeCallbacks(hideRunnable)
    }
}
