package nl.giejay.android.tv.immich.shared.prefs

import androidx.preference.Preference
import nl.giejay.android.tv.immich.R

data object ViewSlideshowDisplayPrefScreen : PrefScreen(
    titleRes = R.string.display,
    key = "view_slideshow_display",
    children = listOf(
        PrefCategory(
            children = listOf(
                SLIDER_SHOW_PROGRESS_BAR,
                SLIDER_OVERLAY_ON_REQUEST,
                SLIDER_AUTO_HIDE_CONTROLS,
                SLIDER_ONLY_USE_THUMBNAILS,
                SLIDER_FORCE_ORIGINAL_VIDEO,
                SLIDER_CORRECT_VERTICAL_VIDEO_COLORS,
                SLIDER_DPAD_SEEK_IN_VIDEO,
                SLIDER_LOAD_EDITED_PHOTO,
                SLIDER_MERGE_PORTRAIT_PHOTOS,
                SLIDER_GLIDE_TRANSFORMATION,
            ),
        ),
    ),
)

data object ViewSlideshowEffectsPrefScreen : PrefScreen(
    titleRes = R.string.effects,
    key = "view_slideshow_effects",
    children = listOf(
        PrefCategory(
            children = listOf(
                SLIDER_ANIMATION_SPEED,
                SLIDER_ZOOM_SCROLL_PANORAMAS,
                SLIDER_ZOOM_EFFECT,
                SLIDER_PAN_EFFECT,
                SLIDER_MAX_CUT_OFF_WIDTH,
                SLIDER_MAX_CUT_OFF_HEIGHT,
            ),
        ),
    ),
)

/**
 * The core slideshow controls live directly on this screen (the pane renders them flat); the
 * remaining fine-tuning stays one step down in the [ViewSlideshowDisplayPrefScreen] and
 * [ViewSlideshowEffectsPrefScreen] screens.
 */
data object ViewSlideshowPrefScreen : PrefScreen(
    titleRes = R.string.slideshow,
    key = "view_slideshow",
    children = listOf(
        PrefCategory(
            children = listOf(
                SLIDER_INTERVAL,
                SLIDER_MERGE_PORTRAIT_PHOTOS,
                SLIDER_ONLY_USE_THUMBNAILS,
                SLIDER_METADATA_CUSTOMIZER,
                ScreenLinkPref(
                    key = "view_slideshow_display",
                    titleRes = R.string.display,
                    summaryRes = R.string.display_desc,
                    target = { ViewSlideshowDisplayPrefScreen },
                ),
                ScreenLinkPref(
                    key = "view_slideshow_effects",
                    titleRes = R.string.effects,
                    summaryRes = R.string.effects_desc,
                    target = { ViewSlideshowEffectsPrefScreen },
                ),
            ),
        ),
    ),
)

data object ViewContentPrefScreen : PrefScreen(
    titleRes = R.string.content,
    key = "view_content",
    children = listOf(
        PrefCategory(
            children = listOf(
                SIMILAR_ASSETS_YEARS_BACK,
                SIMILAR_ASSETS_PERIOD_DAYS,
                RECENT_ASSETS_MONTHS_BACK,
                EXCLUDE_ASSETS_IN_ALBUM,
                SHOW_PARTNER_PHOTOS_IN_TIMELINE,
                ALL_ASSETS_SHOW_FAVORITES_ONLY,
            ),
        ),
    ),
)

data object ViewGeneralPrefScreen : PrefScreen(
    titleRes = R.string.general,
    key = "view_general",
    children = listOf(
        PrefCategory(
            children = listOf(
                PHOTO_LAYOUT,
                LOAD_BACKGROUND_IMAGE,
                IMAGE_CACHE_SIZE_MB,
            ),
        ),
    ),
)

data object ViewPrefScreen : PrefScreen(
    titleRes = R.string.view_settings,
    key = "view",
    children = listOf(
        PrefCategory(
            children = listOf(
                ScreenLinkPref(
                    key = "view_general",
                    titleRes = R.string.general,
                    summaryRes = R.string.general_desc,
                    target = { ViewGeneralPrefScreen },
                ),
                ScreenLinkPref(
                    key = "view_ordering",
                    titleRes = R.string.ordering,
                    summaryRes = R.string.ordering_desc,
                    target = { ViewOrderingPrefScreen },
                ),
                ScreenLinkPref(
                    key = "view_slideshow",
                    titleRes = R.string.slideshow,
                    summaryRes = R.string.slideshow_desc,
                    target = { ViewSlideshowPrefScreen },
                ),
                ScreenLinkPref(
                    key = "view_content",
                    titleRes = R.string.content,
                    summaryRes = R.string.content_desc,
                    target = { ViewContentPrefScreen },
                ),
            ),
        ),
    ),
)

data object ViewOrderingPrefScreen : PrefScreen(
    titleRes = R.string.ordering,
    key = "view_ordering",
    children = listOf(
        PrefCategory(
            children = listOf(
                ALBUMS_SORTING,
                PHOTOS_SORTING,
                ALBUMS_GROUP_BY_DAY,
                ALL_ASSETS_SORTING,
            ),
        ),
    ),
)

data object ScreensaverPrefScreen : PrefScreen(
    titleRes = R.string.screensaver_settings,
    key = "screensaver",
    children = listOf(
        PrefCategory(
            children = listOf(
                SCREENSAVER_ENABLED,
                SCREENSAVER_START_NOW,
                SCREENSAVER_SET,
                SCREENSAVER_INTERVAL,
                SCREENSAVER_TYPE,
                SCREENSAVER_ALBUMS,
                SCREENSAVER_PEOPLE,
                SCREENSAVER_USES_SLIDER_OVERLAY,
                SCREENSAVER_METADATA_CUSTOMIZER,
                SCREENSAVER_INCLUDE_VIDEOS,
                SCREENSAVER_SHOW_FAVORITES_ONLY,
                SCREENSAVER_PLAY_SOUND,
                SCREENSAVER_ANIMATE_ASSET_SLIDE,
            ),
        ),
    ),
)

data object HomeScreenChannelsPrefScreen : PrefScreen(
    titleRes = R.string.home_screen_channels_settings,
    key = "home_screen_channels",
    children = listOf(
        PrefCategory(
            children = listOf(
                ENABLE_HOME_SCREEN_CHANNELS,
                CHANNEL_ALBUMS,
                CHANNEL_REFRESH_NOW,
            ),
        ),
    ),
)

data object DebugPrefScreen : PrefScreen(
    titleRes = R.string.debug_settings,
    key = "debug",
    children = listOf(
        PrefCategory(children = listOf(DEBUG_MODE, USER_ID)),
    ),
    onViewCreated = { prefManager ->
        prefManager.findPreference<Preference>(USER_ID.key())?.summary = PreferenceManager.get(USER_ID)
    },
)
