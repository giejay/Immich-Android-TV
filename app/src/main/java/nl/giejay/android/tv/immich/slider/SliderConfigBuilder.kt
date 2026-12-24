package nl.giejay.android.tv.immich.slider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ANIMATE_ASSET_SLIDE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PLAY_SOUND
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ANIMATION_SPEED
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_AUTO_HIDE_CONTROLS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_CORRECT_VERTICAL_VIDEO_COLORS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_DPAD_SEEK_IN_VIDEO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_FORCE_ORIGINAL_VIDEO
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_GLIDE_TRANSFORMATION
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MAX_CUT_OFF_HEIGHT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MAX_CUT_OFF_WIDTH
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ONLY_USE_THUMBNAILS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_PAN_EFFECT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ZOOM_EFFECT
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ZOOM_SCROLL_PANORAMAS
import nl.giejay.android.tv.immich.shared.prefs.SlideshowTransition
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import nl.giejay.mediaslider.config.EffectsConfig
import nl.giejay.mediaslider.config.ImageConfig
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.PlaybackConfig
import nl.giejay.mediaslider.config.SliderTransition
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.plugin.ControlsOverlayCallbacks
import nl.giejay.mediaslider.plugin.ControlsOverlayPlugin
import nl.giejay.mediaslider.util.LoadMore
import java.util.concurrent.TimeUnit

/** Single construction site for in-app viewer [MediaSliderConfiguration] instances. */
fun buildViewerSliderConfig(
    items: List<SliderItemViewHolder>,
    startPosition: Int = 0,
    loadMore: LoadMore? = null,
    onAssetSelected: (SliderItemViewHolder) -> Unit = {},
    hideMediaCount: Boolean = false,
    totalAssetCount: Int? = null,
): MediaSliderConfiguration {
    val baseOverlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.VIEWER)
    val overlay = if (hideMediaCount) baseOverlay.withoutField(MetaDataType.MEDIA_COUNT) else baseOverlay
    return MediaSliderConfiguration(
        playback = PlaybackConfig(
            startPosition = startPosition,
            interval = PreferenceManager.get(SLIDER_INTERVAL),
            isVideoSoundEnable = true,
            useLargeVideoBuffer = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
            dpadSeeksInVideo = PreferenceManager.get(SLIDER_DPAD_SEEK_IN_VIDEO),
            correctSwappedChroma = PreferenceManager.get(SLIDER_CORRECT_VERTICAL_VIDEO_COLORS),
            hideMediaCount = hideMediaCount,
        ).withAutoHideControls(seconds = PreferenceManager.get(SLIDER_AUTO_HIDE_CONTROLS)),
        image = sharedImageConfig(),
        effects = sharedEffectsConfig(gradiantOverlay = false),
        items = items,
        loadMore = loadMore,
        onAssetSelected = onAssetSelected,
        totalAssetCount = totalAssetCount,
        overlay = overlay,
        sliderStyle = activeSliderStyle(),
    )
}

/** 0 seconds is "off": the controls then keep hiding only during playback, after the default time. */
private fun PlaybackConfig.withAutoHideControls(seconds: Int): PlaybackConfig =
    if (seconds == 0) {
        this
    } else {
        copy(autoHideControlsMs = TimeUnit.SECONDS.toMillis(seconds.toLong()), autoHideControlsWhenPaused = true)
    }

/** Single construction site for screensaver [MediaSliderConfiguration] (DreamService & in-app preview). */
fun buildScreensaverSliderConfig(
    assets: List<Asset>,
    loadMore: LoadMore?,
    scope: CoroutineScope,
    favoriteService: FavoriteService,
): MediaSliderConfiguration {
    val enabledPlugins = PreferenceManager.createEnabledSliderPlugins(scope, favoriteService)
    val controlsPlugin = ControlsOverlayPlugin(
        ControlsOverlayCallbacks(
            allowFavorite = true,
            allowDetails = false,
            allowOverlayEditor = false,
            showProgressBar = false,
            openOnCenterKey = false,
            toggleOnUpDown = true,
            onIntervalChanged = { seconds -> PreferenceManager.save(SCREENSAVER_INTERVAL, seconds) },
            onToggleFavorite = { assetId, newFav ->
                scope.launch { favoriteService.toggleFavorite(assetId, newFav) }
            },
        ),
    )
    return MediaSliderConfiguration(
        playback = PlaybackConfig(
            startPosition = 0,
            interval = PreferenceManager.get(SCREENSAVER_INTERVAL),
            isVideoSoundEnable = PreferenceManager.get(SCREENSAVER_PLAY_SOUND),
            useLargeVideoBuffer = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
            dpadSeeksInVideo = PreferenceManager.get(SLIDER_DPAD_SEEK_IN_VIDEO),
            correctSwappedChroma = PreferenceManager.get(SLIDER_CORRECT_VERTICAL_VIDEO_COLORS),
        ),
        image = sharedImageConfig(),
        effects = sharedEffectsConfig(gradiantOverlay = true),
        items = assets.toSliderItems(
            keepOrder = false,
            mergePortrait = PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS),
        ),
        loadMore = loadMore,
        overlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.SCREENSAVER),
        sliderStyle = activeSliderStyle(),
        controllerPlugins = listOf(controlsPlugin) + enabledPlugins.controllerPlugins,
        viewPlugins = listOf(controlsPlugin) + enabledPlugins.viewPlugins,
        keyEventPlugins = listOf(controlsPlugin) + enabledPlugins.keyEventPlugins,
    )
}

private fun sharedImageConfig(): ImageConfig = ImageConfig(
    isOnlyUseThumbnails = PreferenceManager.get(SLIDER_ONLY_USE_THUMBNAILS),
    maxCutOffHeight = PreferenceManager.get(SLIDER_MAX_CUT_OFF_HEIGHT),
    maxCutOffWidth = PreferenceManager.get(SLIDER_MAX_CUT_OFF_WIDTH),
    glideTransformation = PreferenceManager.get(SLIDER_GLIDE_TRANSFORMATION),
)

private fun sharedEffectsConfig(gradiantOverlay: Boolean): EffectsConfig {
    val animateSlide = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE)
    val (transition, zoomEffectPercent) = resolveTransitionAndZoom(
        animateSlide = animateSlide,
        zoomPercent = PreferenceManager.get(SLIDER_ZOOM_EFFECT),
    )
    return EffectsConfig(
        animationSpeedMillis = PreferenceManager.get(SLIDER_ANIMATION_SPEED),
        enableSlideAnimation = animateSlide,
        transition = transition,
        gradiantOverlay = gradiantOverlay,
        zoomAndScrollPanorama = PreferenceManager.get(SLIDER_ZOOM_SCROLL_PANORAMAS),
        zoomEffectPercent = zoomEffectPercent,
        panEffectPercent = PreferenceManager.get(SLIDER_PAN_EFFECT),
    )
}

internal fun activeSliderStyle() = ThemeRegistry.resolve(
    themeId = PreferenceManager.get(APP_THEME),
    accent = PreferenceManager.get(ACCENT_COLOR),
).toSliderStyle()

/** Slide and fade are pager transitions; Ken Burns cuts and lets the zoom effect do the motion. */
internal fun resolveTransitionAndZoom(animateSlide: Boolean, zoomPercent: Int): Pair<SliderTransition, Int> {
    val transition = when (SlideshowTransition.of(animateSlide, zoomPercent)) {
        SlideshowTransition.FADE -> SliderTransition.FADE
        SlideshowTransition.SLIDE -> SliderTransition.SLIDE
        SlideshowTransition.KEN_BURNS -> SliderTransition.CUT
    }
    val effectiveZoom = if (transition == SliderTransition.SLIDE) 0 else zoomPercent
    return transition to effectiveZoom
}
