@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections
import nl.giejay.mediaslider.transformations.GlideTransformations

private const val DEFAULT_SLIDER_INTERVAL_SECONDS = 6
private const val DEFAULT_CUTOFF_PERCENT = 20
private const val DEFAULT_EFFECT_PERCENT = 50

data object SLIDER_INTERVAL : IntListPref(
    defaultValue = DEFAULT_SLIDER_INTERVAL_SECONDS,
    titleRes = R.string.interval_slideshow,
    summaryRes = R.string.interval_slideshow_desc,
    titlesResourceId = R.array.interval_titles,
    valuesResourceId = R.array.interval_values,
)

data object SLIDER_ANIMATION_SPEED : IntListPref(
    defaultValue = 0,
    titleRes = R.string.slide_animation_speed_ms,
    summaryRes = R.string.slide_animation_speed_desc,
    titlesResourceId = R.array.animation_speed_ms,
    valuesResourceId = R.array.animation_speed_ms,
)

data object SLIDER_SHOW_DESCRIPTION : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_description_slideshow,
    summaryRes = R.string.show_description_slideshow_desc,
)

data object SLIDER_SHOW_PROGRESS_BAR : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_progress_bar_slideshow,
    summaryRes = R.string.show_progress_bar_slideshow_desc,
)

data object SLIDER_OVERLAY_ON_REQUEST : BooleanPref(
    defaultValue = false,
    titleRes = R.string.overlay_on_request,
    summaryRes = R.string.overlay_on_request_desc,
)

/** Seconds without input before the slideshow controls hide, also while paused; 0 is off. */
data object SLIDER_AUTO_HIDE_CONTROLS : IntListPref(
    defaultValue = 0,
    titleRes = R.string.auto_hide_controls,
    summaryRes = R.string.auto_hide_controls_desc,
    titlesResourceId = R.array.auto_hide_controls_titles,
    valuesResourceId = R.array.auto_hide_controls_values,
)

data object SLIDER_SHOW_MEDIA_COUNT : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_media_count_slideshow,
    summaryRes = R.string.show_media_count_slideshow_desc,
)

data object SLIDER_SHOW_DATE : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_date_slideshow,
    summaryRes = R.string.show_date_slideshow_desc,
)

data object SLIDER_SHOW_DATE_TOP_LEFT : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_date_top_left,
    summaryRes = R.string.show_date_top_left_viewer_desc,
)

data object SLIDER_SHOW_CITY : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_city,
    summaryRes = R.string.show_city_desc,
)

data object SLIDER_METADATA_CUSTOMIZER : ActionPref(
    keyOverride = null,
    titleRes = R.string.customize_metadata_viewer,
    summaryRes = R.string.configure_metadata_viewer,
    onClick = { _, navController ->
        navController.navigate(
            AlbumFragmentDirections.actionGlobalOverlayEditor(screen = MetaDataScreen.VIEWER),
        )
        true
    },
)

data object SLIDER_ONLY_USE_THUMBNAILS : BooleanPref(
    defaultValue = true,
    titleRes = R.string.use_hd_thumbnails,
    summaryRes = R.string.use_hd_thumbnails_text,
)

data object SLIDER_MERGE_PORTRAIT_PHOTOS : BooleanPref(
    defaultValue = true,
    titleRes = R.string.merge_portrait_photos,
    summaryRes = R.string.merge_portrait_photos_desc,
)

data object SLIDER_MAX_CUT_OFF_WIDTH : IntSeekbarPref(
    defaultValue = DEFAULT_CUTOFF_PERCENT,
    titleRes = R.string.safe_center_crop_max_cutoff_width,
    summaryRes = R.string.safe_center_crop_max_cutoff_width_desc,
)

data object SLIDER_MAX_CUT_OFF_HEIGHT : IntSeekbarPref(
    defaultValue = DEFAULT_CUTOFF_PERCENT,
    titleRes = R.string.safe_center_crop_max_cutoff_height,
    summaryRes = R.string.safe_center_crop_max_cutoff_height_desc,
)

data object SLIDER_GLIDE_TRANSFORMATION : EnumPref<GlideTransformations>(
    defaultValue = GlideTransformations.CENTER_INSIDE,
    titleRes = R.string.photo_transformation,
    summaryRes = R.string.photo_transformation_desc,
    titlesResourceId = R.array.glide_transformation_labels,
    valuesResourceId = R.array.glide_transformation_keys,
) {
    override fun fromPrefValue(prefValue: String): GlideTransformations =
        GlideTransformations.valueOfSafe(prefValue, defaultValue)
}

data object SLIDER_ZOOM_SCROLL_PANORAMAS : BooleanPref(
    defaultValue = false,
    titleRes = R.string.zoom_scroll_panoramas,
    summaryRes = R.string.zoom_scroll_panoramas_desc,
)

data object SLIDER_ZOOM_EFFECT : IntSeekbarPref(
    defaultValue = DEFAULT_EFFECT_PERCENT,
    titleRes = R.string.zoom_effect_percent,
    summaryRes = R.string.zoom_effect_percent_desc,
)

data object SLIDER_PAN_EFFECT : IntSeekbarPref(
    defaultValue = DEFAULT_EFFECT_PERCENT,
    titleRes = R.string.pan_effect_percent,
    summaryRes = R.string.pan_effect_percent_desc,
)

data object SLIDER_FORCE_ORIGINAL_VIDEO : BooleanPref(
    defaultValue = false,
    titleRes = R.string.force_original_video,
    summaryRes = R.string.force_original_video_desc,
)

data object SLIDER_CORRECT_VERTICAL_VIDEO_COLORS : BooleanPref(
    defaultValue = false,
    titleRes = R.string.correct_vertical_video_colors,
    summaryRes = R.string.correct_vertical_video_colors_desc,
)

data object SLIDER_DPAD_SEEK_IN_VIDEO : BooleanPref(
    defaultValue = false,
    titleRes = R.string.dpad_seek_in_video,
    summaryRes = R.string.dpad_seek_in_video_desc,
)

data object SLIDER_LOAD_EDITED_PHOTO : BooleanPref(
    defaultValue = false,
    titleRes = R.string.load_edited_photo,
    summaryRes = R.string.load_edited_photo_desc,
)
