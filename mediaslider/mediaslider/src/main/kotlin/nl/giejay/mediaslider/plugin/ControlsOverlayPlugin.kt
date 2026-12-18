package nl.giejay.mediaslider.plugin

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.overlay.SliderStyle
import nl.giejay.mediaslider.view.MediaSliderController
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val BAR_BOTTOM_MARGIN_DP = 22
private const val PROGRESS_HEIGHT_DP = 3
private const val BAR_ELEVATION_DP = 24f
private const val VIDEO_PROGRESS_POLL_MS = 500L
private const val SECONDS_PER_MINUTE = 60L
private const val MILLIS_PER_SECOND = 1_000L

/**
 * Floating glass Bento slideshow controls bar + slim bottom slide progress bar (ADR 0002).
 * Shown on D-pad Center / Enter / Down in interactive playback, or toggled with Up / Down
 * during the screensaver while Center / Enter remains free to exit.
 */
@Suppress("TooManyFunctions")
class ControlsOverlayPlugin(
    private val callbacks: ControlsOverlayCallbacks = ControlsOverlayCallbacks(),
) : SliderViewPlugin, SliderControllerPlugin, SliderKeyEventPlugin {

    private var views: ControlsBarViews? = null
    private var rootParent: ConstraintLayout? = null
    private var currentConfig: MediaSliderConfiguration? = null
    private var currentController: MediaSliderController? = null
    private var currentItem: SliderItemViewHolder? = null
    private var currentIndex: Int = 0
    private var isVideoItem: Boolean = false
    private var isShuffleActive: Boolean = false
    private var isSeeking: Boolean = false
    private var consumedBackDown: Boolean = false

    private var handler: Handler? = null
    private val autoHideRunnable = Runnable { hideControls() }
    private val videoPollRunnable = object : Runnable {
        override fun run() {
            updateVideoProgress()
            if (views?.rootContainer?.visibility == View.VISIBLE) {
                handler?.postDelayed(this, VIDEO_PROGRESS_POLL_MS)
            }
        }
    }

    override fun attachView(rootView: ConstraintLayout) {
        handler = Handler(Looper.getMainLooper())
        rootParent = rootView
        val context = rootView.context
        val built = ControlsPillFactory.build(context, SliderStyle(), onInteraction = ::rescheduleAutoHide)
        built.rootContainer.elevation = BAR_ELEVATION_DP * context.resources.displayMetrics.density
        views = built

        val barParams = ConstraintLayout.LayoutParams(
            ConstraintLayout.LayoutParams.WRAP_CONTENT,
            ConstraintLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            bottomMargin = (BAR_BOTTOM_MARGIN_DP * context.resources.displayMetrics.density).toInt()
        }
        val trackParams = ConstraintLayout.LayoutParams(
            ConstraintLayout.LayoutParams.MATCH_CONSTRAINT,
            (PROGRESS_HEIGHT_DP * context.resources.displayMetrics.density).toInt().coerceAtLeast(1),
        ).apply {
            bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
        }
        rootView.addView(built.progressTrack, trackParams)
        rootView.addView(built.rootContainer, barParams)
        wireButtonListeners(built)
    }

    override fun onLoadConfig(context: SliderViewPluginContext, config: MediaSliderConfiguration) {
        currentConfig = config
        currentController = context.controller
        refreshAppearance()
        updateBottomProgress(index = config.playback.startPosition, total = config.items.size)
    }

    override fun onPageSettled(
        context: SliderViewPluginContext,
        config: MediaSliderConfiguration,
        sliderItem: SliderItemViewHolder,
        sliderItemIndex: Int,
        handler: Handler,
    ) {
        currentConfig = config
        currentController = context.controller
        currentItem = sliderItem
        currentIndex = sliderItemIndex
        isVideoItem = sliderItem.type == SliderItemType.VIDEO
        updateBottomProgress(sliderItemIndex, config.items.size)
        syncBarState()
    }

    override fun onConfigureController(context: ControllerPluginContext) {
        currentConfig = context.config
        currentController = context.controller
        currentItem = context.sliderItem
        currentIndex = context.sliderItemIndex
        isVideoItem = context.isVideo
        syncBarState()
    }

    override fun onSlideshowStarted(
        itemType: SliderItemType?,
        controller: MediaSliderController,
        config: MediaSliderConfiguration,
        context: Context,
        handler: Handler,
    ) {
        currentController = controller
        currentConfig = config
        syncPlayPauseIcon()
        rescheduleAutoHide()
    }

    override fun onSlideShowStopped(controller: MediaSliderController, handler: Handler) {
        currentController = controller
        syncPlayPauseIcon()
        cancelAutoHide()
    }

    override fun onVideoStateChanged(isPlaying: Boolean, isMuted: Boolean) {
        syncPlayPauseIcon()
        views?.muteIcon?.setImageResource(if (isMuted) R.drawable.ic_slider_mute else R.drawable.ic_slider_unmute)
        if (isVideoItem) {
            rescheduleAutoHide()
            if (views?.rootContainer?.visibility == View.VISIBLE) {
                startVideoPolling()
            }
        }
    }

    override fun onKeyDown(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult {
        currentController = state.controller
        currentConfig = state.config
        val visible = views?.rootContainer?.visibility == View.VISIBLE
        if (visible) {
            rescheduleAutoHide()
            return handleKeyWhenVisible(event)
        }
        return handleKeyWhenHidden(event)
    }

    override fun onKeyUp(event: KeyEvent, state: SliderKeyEventState): SliderKeyEventResult =
        if (event.keyCode == KeyEvent.KEYCODE_BACK && consumedBackDown) {
            consumedBackDown = false
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }

    override fun onDestroy(context: SliderViewPluginContext) = cleanup()

    override fun onDestroy(controller: MediaSliderController) = cleanup()

    private fun handleKeyWhenVisible(event: KeyEvent): SliderKeyEventResult = when (event.keyCode) {
        KeyEvent.KEYCODE_BACK -> {
            consumedBackDown = true
            hideControls()
            SliderKeyEventResult.HANDLED_CONSUME
        }
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
            if (shouldHideOnVerticalKey(isUp = event.keyCode == KeyEvent.KEYCODE_DPAD_UP)) {
                hideControls()
                SliderKeyEventResult.HANDLED_CONSUME
            } else {
                SliderKeyEventResult.DISPATCH_TO_SUPER
            }
        }
        KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_MENU -> if (callbacks.allowDetails) {
            hideControls()
            callbacks.onOpenDetails()
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }
        else -> SliderKeyEventResult.DISPATCH_TO_SUPER
    }

    private fun handleKeyWhenHidden(event: KeyEvent): SliderKeyEventResult = when (event.keyCode) {
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        -> if (callbacks.openOnCenterKey) {
            showControls()
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }
        KeyEvent.KEYCODE_DPAD_DOWN -> {
            showControls()
            SliderKeyEventResult.HANDLED_CONSUME
        }
        KeyEvent.KEYCODE_DPAD_UP -> if (callbacks.toggleOnUpDown) {
            showControls()
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }
        KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_MENU -> if (callbacks.allowDetails) {
            callbacks.onOpenDetails()
            SliderKeyEventResult.HANDLED_CONSUME
        } else {
            SliderKeyEventResult.UNHANDLED
        }
        else -> SliderKeyEventResult.UNHANDLED
    }

    private fun shouldHideOnVerticalKey(isUp: Boolean): Boolean = when {
        !callbacks.toggleOnUpDown -> false
        !isVideoItem -> true
        else -> {
            val seekBarFocused = views?.seekBar?.hasFocus() == true
            if (isUp) seekBarFocused else !seekBarFocused
        }
    }

    fun showControls() {
        val v = views ?: return
        consumedBackDown = false
        syncBarState()
        v.rootContainer.visibility = View.VISIBLE
        currentController?.setControlsVisible(true)
        v.playPauseButton.requestFocus()
        if (isVideoItem) startVideoPolling()
        rescheduleAutoHide()
    }

    fun hideControls() {
        cancelAutoHide()
        stopVideoPolling()
        views?.rootContainer?.visibility = View.GONE
        currentController?.setControlsVisible(false)
    }

    private fun wireButtonListeners(v: ControlsBarViews) {
        v.previousButton.setOnClickListener {
            rescheduleAutoHide()
            currentController?.goToPreviousAsset()
        }
        v.playPauseButton.setOnClickListener {
            if (isVideoItem) {
                currentController?.toggleVideoPlayPause()
            } else {
                currentController?.toggleSlideshow(showPlayIndicator = false)
            }
            syncPlayPauseIcon()
            rescheduleAutoHide()
        }
        v.nextButton.setOnClickListener {
            rescheduleAutoHide()
            currentController?.goToNextAsset()
        }
        v.muteButton.setOnClickListener {
            currentController?.toggleMute()
            rescheduleAutoHide()
        }
        v.externalPlayerButton.setOnClickListener {
            openInExternalPlayer(v.externalPlayerButton.context)
        }
        v.intervalButton.setOnClickListener {
            val current = currentConfig?.playback?.interval ?: ControlsIntervalCycler.PRESETS.first()
            val next = ControlsIntervalCycler.nextInterval(current)
            currentController?.updateInterval(next)
            v.intervalLabel.text = v.intervalLabel.context.getString(R.string.slider_controls_interval_seconds, next)
            callbacks.onIntervalChanged(next)
            rescheduleAutoHide()
        }
        v.shuffleButton.setOnClickListener {
            isShuffleActive = true
            currentController?.shuffleItems()
            refreshAppearance()
            rescheduleAutoHide()
        }
        v.detailsButton.setOnClickListener {
            hideControls()
            callbacks.onOpenDetails()
        }
        v.favoriteButton.setOnClickListener {
            val main = currentItem?.mainItem ?: return@setOnClickListener
            val nextFav = !main.isFavorite
            main.isFavorite = nextFav
            syncFavoriteIcon(nextFav)
            callbacks.onToggleFavorite(main.id, nextFav)
            rescheduleAutoHide()
        }
        v.overlayButton.setOnClickListener {
            hideControls()
            callbacks.onOpenOverlay()
        }
        v.seekBar.setOnSeekBarChangeListener(seekBarListener())
    }

    private fun seekBarListener(): SeekBar.OnSeekBarChangeListener =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(seekBar: SeekBar) {
                isSeeking = true
                cancelAutoHide()
            }

            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    currentController?.currentPlayer?.seekTo(progress.toLong() * MILLIS_PER_SECOND)
                }
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                isSeeking = false
                updateVideoProgress()
                startVideoPolling()
                rescheduleAutoHide()
            }
        }

    private fun syncBarState() {
        val v = views ?: return
        val cfg = currentConfig
        val item = currentItem
        val hasSecondary = item?.hasSecondaryItem() == true
        v.intervalLabel.text = v.intervalLabel.context.getString(
            R.string.slider_controls_interval_seconds,
            cfg?.playback?.interval ?: ControlsIntervalCycler.PRESETS.first(),
        )
        v.muteButton.visibility = if (isVideoItem) View.VISIBLE else View.GONE
        val hasExternal = isVideoItem && !item?.url.isNullOrBlank()
        v.externalPlayerButton.visibility = if (hasExternal) View.VISIBLE else View.GONE
        v.videoProgressRow.visibility = if (isVideoItem) View.VISIBLE else View.GONE
        v.detailsButton.visibility = if (callbacks.allowDetails) View.VISIBLE else View.GONE
        v.favoriteButton.visibility = if (callbacks.allowFavorite && !hasSecondary) View.VISIBLE else View.GONE
        v.overlayButton.visibility = if (callbacks.allowOverlayEditor) View.VISIBLE else View.GONE
        syncPlayPauseIcon()
        syncFavoriteIcon(item?.mainItem?.isFavorite == true)
        wireFocusOrder(v, isVideoItem)
        refreshAppearance()
        if (isVideoItem && v.rootContainer.visibility == View.VISIBLE) {
            updateVideoProgress()
            startVideoPolling()
        } else {
            stopVideoPolling()
        }
    }

    private fun wireFocusOrder(v: ControlsBarViews, showSeekRow: Boolean) {
        val rowButtons = listOf(
            v.previousButton,
            v.playPauseButton,
            v.nextButton,
            v.muteButton,
            v.externalPlayerButton,
            v.intervalButton,
            v.shuffleButton,
            v.detailsButton,
            v.favoriteButton,
            v.overlayButton,
        ).filter { it.visibility == View.VISIBLE }

        rowButtons.forEachIndexed { idx, btn ->
            btn.nextFocusLeftId = rowButtons.getOrNull(idx - 1)?.id ?: btn.id
            btn.nextFocusRightId = rowButtons.getOrNull(idx + 1)?.id ?: btn.id
            btn.nextFocusUpId = if (showSeekRow) v.seekBar.id else btn.id
            btn.nextFocusDownId = btn.id
        }
        v.seekBar.nextFocusUpId = v.seekBar.id
        v.seekBar.nextFocusDownId = v.playPauseButton.id
    }

    private fun syncPlayPauseIcon() {
        val v = views ?: return
        val playing = if (isVideoItem) {
            currentController?.currentPlayer?.isPlaying == true
        } else {
            currentController?.slideShowPlaying == true
        }
        v.playPauseIcon.setImageResource(if (playing) R.drawable.ic_slider_pause else R.drawable.ic_slider_play)
        v.playPauseButton.contentDescription = v.playPauseButton.context.getString(
            if (playing) R.string.media_pause else R.string.media_play,
        )
    }

    private fun syncFavoriteIcon(isFavorite: Boolean) {
        val v = views ?: return
        v.favoriteIcon.setImageResource(if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
        refreshAppearance()
    }

    private fun refreshAppearance() {
        val v = views ?: return
        val style = currentConfig?.sliderStyle ?: SliderStyle()
        val isFav = currentItem?.mainItem?.isFavorite == true
        ControlsPillFactory.applyStyle(v, style, isShuffleActive, isFav)
    }

    private fun updateBottomProgress(index: Int, total: Int) {
        val v = views ?: return
        if (!callbacks.showProgressBar || total <= 1) {
            v.progressTrack.visibility = View.GONE
            return
        }
        v.progressTrack.visibility = View.VISIBLE
        v.progressTrack.post {
            val trackW = v.progressTrack.width
            if (trackW > 0) {
                val fraction = ((index + 1).coerceIn(1, total).toFloat() / total.toFloat())
                v.progressFill.layoutParams = FrameLayout.LayoutParams(
                    (trackW * fraction).toInt().coerceAtLeast(1),
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
            }
        }
    }

    private fun updateVideoProgress() {
        val v = views
        val player = currentController?.currentPlayer
        val duration = player?.contentDuration ?: 0L
        if (v == null || player == null || duration <= 0L) return
        val pos = player.currentPosition.coerceAtLeast(0L)
        if (!isSeeking) {
            val maxSec = (duration / MILLIS_PER_SECOND).toInt().coerceAtLeast(1)
            if (v.seekBar.max != maxSec) v.seekBar.max = maxSec
            v.seekBar.progress = (pos / MILLIS_PER_SECOND).toInt()
        }
        v.positionText.text = formatDuration(pos)
        v.durationText.text = formatDuration(duration)
    }

    private fun formatDuration(ms: Long): String {
        val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
        return String.format(
            Locale.getDefault(),
            "%d:%02d",
            totalSec / SECONDS_PER_MINUTE,
            totalSec % SECONDS_PER_MINUTE,
        )
    }

    private fun openInExternalPlayer(context: Context) {
        val url = currentItem?.url ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(Uri.parse(url), "video/*") }
        val chooser = Intent.createChooser(intent, context.getString(R.string.open_in_external_player))
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.no_external_player_found, Toast.LENGTH_SHORT).show()
        }
    }

    private fun rescheduleAutoHide() {
        cancelAutoHide()
        val isPlaying = if (isVideoItem) {
            currentController?.currentPlayer?.isPlaying == true
        } else {
            currentController?.slideShowPlaying == true
        }
        val timeout = currentConfig?.playback?.autoHideControlsMs ?: return
        if (views?.rootContainer?.visibility == View.VISIBLE && isPlaying && timeout > 0L) {
            handler?.postDelayed(autoHideRunnable, timeout)
        }
    }

    private fun cancelAutoHide() {
        handler?.removeCallbacks(autoHideRunnable)
    }

    private fun startVideoPolling() {
        handler?.removeCallbacks(videoPollRunnable)
        handler?.post(videoPollRunnable)
    }

    private fun stopVideoPolling() {
        handler?.removeCallbacks(videoPollRunnable)
    }

    private fun cleanup() {
        cancelAutoHide()
        stopVideoPolling()
        views?.let { built ->
            (built.rootContainer.parent as? ViewGroup)?.removeView(built.rootContainer)
            (built.progressTrack.parent as? ViewGroup)?.removeView(built.progressTrack)
        }
        handler = null
        views = null
        rootParent = null
        currentController = null
        currentConfig = null
    }
}
