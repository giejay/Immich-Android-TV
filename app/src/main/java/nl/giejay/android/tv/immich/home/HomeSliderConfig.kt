package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ANIMATE_ASSET_SLIDE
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
import nl.giejay.android.tv.immich.shared.util.toSliderItems
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.MetaDataType

internal fun buildHomeSliderConfig(
    assets: List<Asset>,
    startAssetId: String? = null,
    isMemory: Boolean = false,
): MediaSliderConfiguration {
    val mergePortrait = !isMemory && PreferenceManager.get(SLIDER_MERGE_PORTRAIT_PHOTOS)
    val sliderItems = assets.toSliderItems(keepOrder = true, mergePortrait = mergePortrait)
    val startIndex = startAssetId?.let { id ->
        sliderItems.indexOfFirst { it.ids().contains(id) }.coerceAtLeast(0)
    } ?: 0
    val baseOverlay = PreferenceManager.resolveOverlayLayout(MetaDataScreen.VIEWER)
    val overlay = if (isMemory) baseOverlay.withoutField(MetaDataType.MEDIA_COUNT) else baseOverlay

    return MediaSliderConfiguration(
        startIndex,
        PreferenceManager.get(SLIDER_INTERVAL),
        PreferenceManager.get(SLIDER_ONLY_USE_THUMBNAILS),
        isVideoSoundEnable = true,
        sliderItems,
        null,
        animationSpeedMillis = PreferenceManager.get(SLIDER_ANIMATION_SPEED),
        maxCutOffHeight = PreferenceManager.get(SLIDER_MAX_CUT_OFF_HEIGHT),
        maxCutOffWidth = PreferenceManager.get(SLIDER_MAX_CUT_OFF_WIDTH),
        glideTransformation = PreferenceManager.get(SLIDER_GLIDE_TRANSFORMATION),
        enableSlideAnimation = PreferenceManager.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
        gradiantOverlay = false,
        overlay = overlay,
        zoomAndScrollPanorama = PreferenceManager.get(SLIDER_ZOOM_SCROLL_PANORAMAS),
        zoomEffectPercent = PreferenceManager.get(SLIDER_ZOOM_EFFECT),
        panEffectPercent = PreferenceManager.get(SLIDER_PAN_EFFECT),
        useLargeVideoBuffer = PreferenceManager.get(SLIDER_FORCE_ORIGINAL_VIDEO),
        dpadSeeksInVideo = PreferenceManager.get(SLIDER_DPAD_SEEK_IN_VIDEO),
    )
}
