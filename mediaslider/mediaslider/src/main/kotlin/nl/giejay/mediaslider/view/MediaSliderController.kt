package nl.giejay.mediaslider.view

import android.content.Context
import android.os.Handler
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.viewpager.widget.ViewPager
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.plugin.ControllerPluginContext
import nl.giejay.mediaslider.plugin.SliderKeyEventResult
import nl.giejay.mediaslider.plugin.SliderKeyEventState
import nl.giejay.mediaslider.util.MediaSliderListener
import nl.giejay.mediaslider.util.findActivity
import timber.log.Timber

private const val MILLIS_PER_SECOND = 1_000L
private const val PLAY_INDICATOR_DURATION_MS = 2_000L

/**
 * Coordinates slideshow timing, pager transitions, ExoPlayer state, wake-lock, and plugin hooks.
 * Interactive chrome is owned by [nl.giejay.mediaslider.plugin.ControlsOverlayPlugin] (ADR 0002).
 */
@Suppress("TooManyFunctions")
class MediaSliderController(
    private val context: Context,
    private val mainHandler: Handler,
    private val pager: ViewPager,
    private val playButtonView: View,
    private val controllerRootView: View,
    private val onShuffleItems: () -> Unit = {},
) {
    private lateinit var config: MediaSliderConfiguration

    var slideShowPlaying: Boolean = false
        private set

    private val transitionAnimator = PagerTransitionAnimator()

    private var _isControllerVisible = false
    val isControllerVisible: Boolean get() = _isControllerVisible

    /** Currently active ExoPlayer (for the video page currently in view). */
    var currentPlayer: ExoPlayer? = null
        private set

    /** The direction chosen last, so a paused slideshow resumes the way it was going. */
    var slideshowDirection = SlideshowDirection.FORWARD
        private set

    /** The direction the slideshow is moving in, or null while it is stopped. */
    val runningDirection: SlideshowDirection? get() = slideshowDirection.takeIf { slideShowPlaying }

    private val advanceRunnable = Runnable { advance() }

    fun initialize(config: MediaSliderConfiguration) {
        this.config = config
    }

    fun setCurrentPlayer(player: ExoPlayer?) {
        currentPlayer = player
    }

    fun currentSlideIndex(): Int = pager.currentItem

    fun totalSlides(): Int = if (::config.isInitialized) config.items.size else 0

    fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED && slideShowPlaying) advance()
    }

    fun onIsPlayingChanged(isPlaying: Boolean) {
        val muted = (currentPlayer?.volume ?: 0f) == 0f
        if (::config.isInitialized) {
            config.controllerPlugins.forEach { it.onVideoStateChanged(isPlaying, muted) }
        }
        updateKeepScreenOn()
    }

    fun onPlayerError(error: PlaybackException) {
        Timber.e(error, "Player error")
        if (slideShowPlaying) advance()
        updateKeepScreenOn()
    }

    fun toggleSlideshow(showPlayIndicator: Boolean, direction: SlideshowDirection = slideshowDirection) {
        if (slideShowPlaying) {
            slideShowPlaying = false
            removeGoToAssetCallbackFromMainHandler()
            config.controllerPlugins.forEach { it.onSlideShowStopped(this, mainHandler) }
        } else {
            startSlideshow(direction)
        }
        updateKeepScreenOn()
        if (showPlayIndicator) showTemporaryPlayIndicator()
    }

    /**
     * What the slideshow button for [direction] does: start from the current photo or video, turn a
     * slideshow around that runs the other way, or stop one that already runs this way.
     */
    fun startTurnOrStopSlideshow(direction: SlideshowDirection) {
        if (runningDirection == direction) {
            toggleSlideshow(showPlayIndicator = false)
            return
        }
        // Resumes a paused video, because only the end of it moves the slideshow on.
        if (!isVideoOverOrBroken()) currentPlayer?.play()
        startSlideshow(direction)
        updateKeepScreenOn()
    }

    private fun startSlideshow(direction: SlideshowDirection) {
        slideShowPlaying = true
        slideshowDirection = direction
        val itemType = currentItemTypeOrNull()
        if (itemType == SliderItemType.IMAGE) startTimerNextAsset()
        config.controllerPlugins.forEach { it.onSlideshowStarted(itemType, this, config, context, mainHandler) }
        // A video that is over or broken gives no signal to move on any more.
        if (itemType == SliderItemType.VIDEO && isVideoOverOrBroken()) advance()
    }

    private fun isVideoOverOrBroken(): Boolean =
        currentPlayer?.let { it.playbackState == Player.STATE_ENDED || it.playerError != null } == true

    private fun advance() = when (slideshowDirection) {
        SlideshowDirection.FORWARD -> goToNextAsset()
        SlideshowDirection.BACKWARD -> goToPreviousAsset()
    }

    fun startTimerNextAsset() {
        removeGoToAssetCallbackFromMainHandler()
        val intervalMs = config.playback.interval * MILLIS_PER_SECOND
        mainHandler.postDelayed(advanceRunnable, intervalMs)
        config.controllerPlugins.forEach { it.onAssetTimerStarted(intervalMs, this, config, context, mainHandler) }
    }

    fun removeGoToAssetCallbackFromMainHandler() {
        mainHandler.removeCallbacks(advanceRunnable)
    }

    fun cancelNextAssetTimer() {
        removeGoToAssetCallbackFromMainHandler()
        config.controllerPlugins.forEach { it.onSlideShowStopped(this, mainHandler) }
    }

    fun skipToNextAndRestartTimer() {
        removeGoToAssetCallbackFromMainHandler()
        goToNextAsset()
    }

    fun skipToPreviousAndRestartTimer() {
        removeGoToAssetCallbackFromMainHandler()
        goToPreviousAsset()
    }

    fun updateInterval(seconds: Int) {
        if (!::config.isInitialized) return
        config.playback = config.playback.copy(interval = seconds)
        if (slideShowPlaying && currentItemTypeOrNull() == SliderItemType.IMAGE) {
            startTimerNextAsset()
        }
    }

    fun shuffleItems() = onShuffleItems()

    fun goToNextAsset() {
        val count = pager.adapter?.count ?: 0
        if (count == 0) return
        val next = if (pager.currentItem < count - 1) pager.currentItem + 1 else 0
        transitionAnimator.moveToPage(pager, next, config.effects.transition, config.effects.enableSlideAnimation)
        if (!isControllerVisible) restorePagerFocus()
    }

    fun goToPreviousAsset() {
        val count = pager.adapter?.count ?: 0
        if (count == 0) return
        val prev = (if (pager.currentItem == 0) count else pager.currentItem) - 1
        transitionAnimator.moveToPage(pager, prev, config.effects.transition, config.effects.enableSlideAnimation)
        if (!isControllerVisible) restorePagerFocus()
    }

    fun setControlsVisible(visible: Boolean) {
        _isControllerVisible = visible
        if (::config.isInitialized) {
            config.controllerPlugins.forEach {
                it.onControllerVisibilityChanged(visible, controllerRootView, this, config)
            }
        }
        if (!visible) restorePagerFocus()
    }

    fun configureController(sliderItem: SliderItemViewHolder, sliderItemIndex: Int) {
        if (!::config.isInitialized) return
        val isVideo = sliderItem.type == SliderItemType.VIDEO
        val pluginContext = ControllerPluginContext(
            context = context,
            rootView = controllerRootView,
            config = config,
            sliderItem = sliderItem,
            sliderItemIndex = sliderItemIndex,
            isVideo = isVideo,
            hasSecondaryItem = sliderItem.hasSecondaryItem(),
            controller = this,
        )
        config.controllerPlugins.forEach { it.onConfigureController(pluginContext) }
        if (isVideo) {
            val player = currentPlayer
            val muted = (player?.volume ?: 0f) == 0f
            config.controllerPlugins.forEach { it.onVideoStateChanged(player?.isPlaying == true, muted) }
        }
    }

    fun toggleVideoPlayPause(): Boolean {
        val player = currentPlayer ?: return false
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.contentDuration > 0 && player.currentPosition >= player.contentDuration) {
                player.seekToDefaultPosition()
            }
            player.play()
        }
        return true
    }

    fun toggleMute(): Boolean {
        val player = currentPlayer ?: return false
        val mute = player.volume > 0f
        player.volume = if (mute) 0f else 1f
        config.playback = config.playback.copy(isVideoSoundEnable = !mute)
        if (::config.isInitialized) {
            config.controllerPlugins.forEach { it.onVideoStateChanged(player.isPlaying, mute) }
        }
        return true
    }

    fun dispatchKeyEvent(event: KeyEvent, superDispatch: () -> Boolean): Boolean {
        val itemType = currentItemTypeOrNull()
        val pluginState = SliderKeyEventState(
            isControllerVisible = isControllerVisible,
            isSlideshowPlaying = slideShowPlaying,
            currentItemType = itemType,
            controller = this,
            config = config,
        )
        val pluginOutcome = when (event.action) {
            KeyEvent.ACTION_UP -> dispatchPlugins(event, pluginState, isKeyUp = true)
            KeyEvent.ACTION_DOWN -> dispatchPlugins(event, pluginState, isKeyUp = false)
            else -> SliderKeyEventResult.UNHANDLED
        }
        return when (pluginOutcome) {
            SliderKeyEventResult.HANDLED_CONSUME,
            SliderKeyEventResult.HANDLED_CONTINUE,
            -> true
            SliderKeyEventResult.DISPATCH_TO_SUPER -> superDispatch()
            SliderKeyEventResult.UNHANDLED -> handleFallbackKeyDown(event, itemType, superDispatch)
        }
    }

    private fun dispatchPlugins(
        event: KeyEvent,
        state: SliderKeyEventState,
        isKeyUp: Boolean,
    ): SliderKeyEventResult {
        var continued = false
        for (plugin in config.keyEventPlugins) {
            val result = if (isKeyUp) plugin.onKeyUp(event, state) else plugin.onKeyDown(event, state)
            when (result) {
                SliderKeyEventResult.HANDLED_CONSUME,
                SliderKeyEventResult.DISPATCH_TO_SUPER,
                -> return result
                SliderKeyEventResult.HANDLED_CONTINUE -> continued = true
                SliderKeyEventResult.UNHANDLED -> Unit
            }
        }
        return if (continued) SliderKeyEventResult.HANDLED_CONTINUE else SliderKeyEventResult.UNHANDLED
    }

    @Suppress("ReturnCount")
    private fun handleFallbackKeyDown(
        event: KeyEvent,
        itemType: SliderItemType?,
        superDispatch: () -> Boolean,
    ): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return if (isControllerVisible) superDispatch() else false
        if (context is MediaSliderListener && context.onButtonPressed(event)) return false
        if (isControllerVisible) return superDispatch()

        if (slideShowPlaying && itemType == SliderItemType.IMAGE) {
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                skipToNextAndRestartTimer()
                return false
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                toggleSlideshow(true)
            }
            return superDispatch()
        }
        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                goToNextAsset()
                false
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                goToPreviousAsset()
                false
            }
            else -> false
        }
    }

    fun stopPlayer() {
        currentPlayer?.let {
            if (it.isPlaying || it.isLoading) it.stop()
        }
        updateKeepScreenOn()
    }

    fun onDestroy() {
        transitionAnimator.cancel(pager)
        if (::config.isInitialized) {
            config.controllerPlugins.forEach { it.onDestroy(this) }
        }
        currentPlayer?.release()
        currentPlayer = null
        // A slide that settles after this must not keep the screen on for the rest of the app.
        slideShowPlaying = false
        setKeepScreenOn(false)
        removeGoToAssetCallbackFromMainHandler()
    }

    private fun showTemporaryPlayIndicator() {
        playButtonView.visibility = View.VISIBLE
        playButtonView.setBackgroundResource(
            if (slideShowPlaying) android.R.drawable.ic_media_play
            else android.R.drawable.ic_media_pause,
        )
        mainHandler.postDelayed({
            playButtonView.visibility = View.GONE
            restorePagerFocus()
        }, PLAY_INDICATOR_DURATION_MS)
    }

    /**
     * Without this the TV sees a running slideshow as idle time and starts its screensaver on top of
     * it (#370). Called on every slide, since a photo slideshow has no player that keeps it awake.
     */
    private fun updateKeepScreenOn() {
        val isVideoPlaying = currentItemTypeOrNull() == SliderItemType.VIDEO && currentPlayer?.isPlaying == true
        setKeepScreenOn(slideShowPlaying || isVideoPlaying)
    }

    private fun setKeepScreenOn(keepOn: Boolean) {
        val window = context.findActivity()?.window ?: return
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (keepOn) window.addFlags(flag) else window.clearFlags(flag)
    }

    fun restorePagerFocus() {
        pager.post {
            if (!pager.hasFocus()) pager.requestFocus()
        }
    }

    private fun currentItemTypeOrNull(): SliderItemType? {
        if (!::config.isInitialized || config.items.isEmpty()) return null
        val idx = pager.currentItem
        return if (idx < config.items.size) config.items[idx].type else null
    }
}
