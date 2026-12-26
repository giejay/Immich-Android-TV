package nl.giejay.mediaslider.plugin

import android.view.View
import nl.giejay.mediaslider.view.SlideshowDirection

/** Links the visible buttons from left to right, with the seek bar above them on a video. */
internal fun ControlsBarViews.wireFocusOrder(showSeekRow: Boolean) {
    val rowButtons = listOf(
        previousButton,
        nextButton,
        slideshowGroup.backwardButton,
        slideshowGroup.forwardButton,
        playPauseButton,
        muteButton,
        externalPlayerButton,
        intervalButton,
        shuffleButton,
        detailsButton,
        favoriteButton,
        overlayButton,
    ).filter { it.visibility == View.VISIBLE }

    rowButtons.forEachIndexed { idx, btn ->
        btn.nextFocusLeftId = rowButtons.getOrNull(idx - 1)?.id ?: btn.id
        btn.nextFocusRightId = rowButtons.getOrNull(idx + 1)?.id ?: btn.id
        btn.nextFocusUpId = if (showSeekRow) seekBar.id else btn.id
        btn.nextFocusDownId = btn.id
    }
    seekBar.nextFocusUpId = seekBar.id
    seekBar.nextFocusDownId = playPauseButton.id
}

/** Where the focus starts: on the video's own play button, or else on the slideshow. */
internal fun ControlsBarViews.focusFirstButton(isVideo: Boolean, running: SlideshowDirection?) {
    val button = when {
        isVideo -> playPauseButton
        running == SlideshowDirection.BACKWARD -> slideshowGroup.backwardButton
        else -> slideshowGroup.forwardButton
    }
    button.requestFocus()
}

/** Shows the controls that belong to a video, or hides them on a photo. */
internal fun ControlsBarViews.showVideoControls(
    isVideo: Boolean,
    canOpenExternally: Boolean,
    running: SlideshowDirection?,
) {
    val videoControls = listOf(videoProgressRow, playPauseButton, muteButton, externalPlayerButton, videoDivider)
    // Hiding the focused button would leave the remote without a focus.
    if (!isVideo && videoControls.any { it.hasFocus() }) focusFirstButton(isVideo = false, running)
    videoControls.forEach { it.visibility = if (isVideo) View.VISIBLE else View.GONE }
    if (!canOpenExternally) externalPlayerButton.visibility = View.GONE
}
