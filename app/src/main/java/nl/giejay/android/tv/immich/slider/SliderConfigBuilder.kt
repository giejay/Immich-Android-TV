package nl.giejay.android.tv.immich.slider

import kotlinx.coroutines.CoroutineScope
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ANIMATE_ASSET_SLIDE
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PLAY_SOUND
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ANIMATION_SPEED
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
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.config.SliderTransition
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.util.LoadMore

/** Single construction site for in-app viewer [MediaSliderConfiguration] instances. */
fun buildViewerSliderConfig(
    items: List<SliderItemViewHolder>,
    startPosition: Int = 0,
    loadMore: LoadMore? = null,
    onAssetSelected: (SliderItemViewHolder) -> Unit = {},
    hideMediaCount: Boolean = false,
): MediaSliderConfiguration {
    val baseOverlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.VIEWER)
    val overlay = if (hideMediaCount) baseOverlay.withoutField(MetaDataType.MEDIA_COUNT) else baseOverlay
    val (transition, zoomEffectPercent) = resolveTransitionAndZoom(
        animateSlide = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
        zoomPercent = PreferenceManager.get(SLIDER_ZOOM_EFFECT),
    )
    return MediaSliderConfiguration(
        startPosition = startPosition,
        interval = PreferenceManager.get(SLIDER_INTERVAL),
        isOnlyUseThumbnails = PreferenceManager.get(SLIDER_ONLY_USE_THUMBNAILS),
        isVideoSoundEnable = true,
        items = items,
        loadMore = loadMore,
        onAssetSelected = onAssetSelected,
        animationSpeedMillis = PreferenceManager.get(SLIDER_ANIMATION_SPEED),
        maxCutOffHeight = PreferenceManager.get(SLIDER_MAX_CUT_OFF_HEIGHT),
        maxCutOffWidth = PreferenceManager.get(SLIDER_MAX_CUT_OFF_WIDTH),
        glideTransformation = PreferenceManager.get(SLIDER_GLIDE_TRANSFORMATION),
        enableSlideAnimation = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
        transition = transition,
        gradiantOverlay = false,
        overlay = overlay,
        sliderStyle = activeSliderStyle(),
        zoomAndScrollPanorama = PreferenceManager.get(SLIDER_ZOOM_SCROLL_PANORAMAS),
        zoomEffectPercent = zoomEffectPercent,
        panEffectPercent = PreferenceManager.get(SLIDER_PAN_EFFECT),
        useLargeVideoBuffer = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
        dpadSeeksInVideo = PreferenceManager.get(SLIDER_DPAD_SEEK_IN_VIDEO),
    )
}

/** Single construction site for screensaver [MediaSliderConfiguration] (DreamService & in-app preview). */
fun buildScreensaverSliderConfig(
    assets: List<Asset>,
    loadMore: LoadMore?,
    scope: CoroutineScope,
    favoriteService: FavoriteService,
): MediaSliderConfiguration {
    val enabledPlugins = PreferenceManager.createEnabledSliderPlugins(scope, favoriteService)
    val (transition, zoomEffectPercent) = resolveTransitionAndZoom(
        animateSlide = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
        zoomPercent = PreferenceManager.get(SLIDER_ZOOM_EFFECT),
    )
    return MediaSliderConfiguration(
        startPosition = 0,
        interval = PreferenceManager.get(SCREENSAVER_INTERVAL),
        isOnlyUseThumbnails = PreferenceManager.get(SLIDER_ONLY_USE_THUMBNAILS),
        isVideoSoundEnable = PreferenceManager.get(SCREENSAVER_PLAY_SOUND),
        items = assets.toSliderItems(
            keepOrder = false,
            mergePortrait = PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS),
        ),
        loadMore = loadMore,
        animationSpeedMillis = PreferenceManager.get(SLIDER_ANIMATION_SPEED),
        maxCutOffHeight = PreferenceManager.get(SLIDER_MAX_CUT_OFF_HEIGHT),
        maxCutOffWidth = PreferenceManager.get(SLIDER_MAX_CUT_OFF_WIDTH),
        glideTransformation = PreferenceManager.get(SLIDER_GLIDE_TRANSFORMATION),
        enableSlideAnimation = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
        transition = transition,
        gradiantOverlay = true,
        overlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.SCREENSAVER),
        sliderStyle = activeSliderStyle(),
        zoomAndScrollPanorama = PreferenceManager.get(SLIDER_ZOOM_SCROLL_PANORAMAS),
        zoomEffectPercent = zoomEffectPercent,
        panEffectPercent = PreferenceManager.get(SLIDER_PAN_EFFECT),
        useLargeVideoBuffer = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
        dpadSeeksInVideo = PreferenceManager.get(SLIDER_DPAD_SEEK_IN_VIDEO),
        controllerPlugins = enabledPlugins.controllerPlugins,
        viewPlugins = enabledPlugins.viewPlugins,
        keyEventPlugins = enabledPlugins.keyEventPlugins,
    )
}

private fun activeSliderStyle() = ThemeRegistry.resolve(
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
