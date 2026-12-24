package nl.giejay.mediaslider.config

import nl.giejay.mediaslider.transformations.GlideTransformations

private const val DEFAULT_SLIDER_INTERVAL_SECONDS = 6
private const val DEFAULT_CUTOFF_PERCENT = 20
private const val DEFAULT_EFFECT_PERCENT = 50
private const val DEFAULT_CONTROLS_AUTO_HIDE_MS = 5_000L

/**
 * Playback timing, audio, and controller behavior for a slider session.
 *
 * @property correctSwappedChroma whether to correct the colours of videos that the GPU draws, for
 * devices that show those wrong
 * @property autoHideControlsMs how long the controls stay on screen without any input
 * @property autoHideControlsWhenPaused whether they also hide while nothing is playing
 */
data class PlaybackConfig(
    val startPosition: Int = 0,
    val interval: Int = DEFAULT_SLIDER_INTERVAL_SECONDS,
    val isVideoSoundEnable: Boolean = true,
    val useLargeVideoBuffer: Boolean = false,
    val dpadSeeksInVideo: Boolean = false,
    val correctSwappedChroma: Boolean = false,
    val hideMediaCount: Boolean = false,
    val autoHideControlsMs: Long = DEFAULT_CONTROLS_AUTO_HIDE_MS,
    val autoHideControlsWhenPaused: Boolean = false,
)

/** Image resolution and cropping options for Glide-backed slide loading. */
data class ImageConfig(
    val isOnlyUseThumbnails: Boolean = true,
    val maxCutOffHeight: Int = DEFAULT_CUTOFF_PERCENT,
    val maxCutOffWidth: Int = DEFAULT_CUTOFF_PERCENT,
    val glideTransformation: GlideTransformations = GlideTransformations.CENTER_INSIDE,
)

/** Page transition and Ken Burns motion parameters for slide playback. */
data class EffectsConfig(
    val animationSpeedMillis: Int = 0,
    val enableSlideAnimation: Boolean = false,
    val transition: SliderTransition = SliderTransition.SLIDE,
    val gradiantOverlay: Boolean = false,
    val zoomAndScrollPanorama: Boolean = false,
    val zoomEffectPercent: Int = DEFAULT_EFFECT_PERCENT,
    val panEffectPercent: Int = DEFAULT_EFFECT_PERCENT,
)
