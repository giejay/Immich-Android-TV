package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import androidx.preference.Preference
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections

data object ViewSlideshowDisplayPrefScreen : PrefScreen(
    titleRes = R.string.display,
    key = "view_slideshow_display",
    children = listOf(
        PrefCategory(
            children = listOf(
                SLIDER_ONLY_USE_THUMBNAILS,
                SLIDER_FORCE_ORIGINAL_VIDEO,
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
                SLIDER_ZOOM_SCROLL_PANORAMAS,
                SLIDER_ZOOM_EFFECT,
                SLIDER_PAN_EFFECT,
                SLIDER_MAX_CUT_OFF_WIDTH,
                SLIDER_MAX_CUT_OFF_HEIGHT,
            ),
        ),
    ),
)

data object ViewSlideshowPrefScreen : PrefScreen(
    titleRes = R.string.slideshow,
    key = "view_slideshow",
    children = listOf(
        PrefCategory(
            children = listOf(
                ActionPref(
                    keyOverride = "view_slideshow_display",
                    titleRes = R.string.display,
                    summaryRes = R.string.display_desc,
                ) { _, navController ->
                    navController.navigate(
                        AlbumFragmentDirections.actionGlobalToSettingsDialog("view_slideshow_display"),
                    )
                    true
                },
                ActionPref(
                    keyOverride = "view_slideshow_effects",
                    titleRes = R.string.effects,
                    summaryRes = R.string.effects_desc,
                ) { _, navController ->
                    navController.navigate(
                        AlbumFragmentDirections.actionGlobalToSettingsDialog("view_slideshow_effects"),
                    )
                    true
                },
                SLIDER_INTERVAL,
                SLIDER_ANIMATION_SPEED,
                SLIDER_SHOW_DATE_TOP_LEFT,
                SLIDER_METADATA_CUSTOMIZER,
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
                LOAD_BACKGROUND_IMAGE,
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
                ActionPref(
                    keyOverride = "view_general",
                    titleRes = R.string.general,
                    summaryRes = R.string.general_desc,
                ) { _, navController ->
                    navController.navigate(AlbumFragmentDirections.actionGlobalToSettingsDialog("view_general"))
                    true
                },
                ActionPref(
                    keyOverride = "view_ordering",
                    titleRes = R.string.ordering,
                    summaryRes = R.string.ordering,
                ) { _, navController ->
                    navController.navigate(AlbumFragmentDirections.actionGlobalToSettingsDialog("view_ordering"))
                    true
                },
                ActionPref(
                    keyOverride = "view_slideshow",
                    titleRes = R.string.slideshow,
                    summaryRes = R.string.slideshow,
                ) { _, navController ->
                    navController.navigate(AlbumFragmentDirections.actionGlobalToSettingsDialog("view_slideshow"))
                    true
                },
                ActionPref(
                    keyOverride = "view_content",
                    titleRes = R.string.content,
                    summaryRes = R.string.content_desc,
                ) { _, navController ->
                    navController.navigate(AlbumFragmentDirections.actionGlobalToSettingsDialog("view_content"))
                    true
                },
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
                SCREENSAVER_START_NOW,
                SCREENSAVER_SET,
                SCREENSAVER_INTERVAL,
                SCREENSAVER_TYPE,
                SCREENSAVER_ALBUMS,
                SCREENSAVER_PEOPLE,
                SCREENSAVER_SHOW_DATE_TOP_LEFT,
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

data class AlbumDetailsSettingsScreen(
    val albumId: String,
    val albumName: String,
) : PrefScreen(
    titleRes = R.string.settings_for,
    key = "album_settings_${albumId}",
    children = listOf(
        PrefCategory(
            titleRes = R.string.ordering,
            children = listOf(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM(albumId, albumName)),
        ),
        PrefCategory(
            titleRes = R.string.filtering,
            children = listOf(
                FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM(albumId, albumName),
                FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM(albumId),
            ),
        ),
    ),
) {
    override fun resolveTitle(context: Context): String =
        context.getString(titleRes, albumName)
}

data object GenericAssetsSettingsScreen : PrefScreen(
    titleRes = R.string.settings,
    key = "generic_assets_settings",
    children = listOf(
        PrefCategory(
            titleRes = R.string.ordering,
            children = listOf(ALL_ASSETS_SORTING),
        ),
        PrefCategory(
            titleRes = R.string.filtering,
            children = listOf(FILTER_CONTENT_TYPE, ALL_ASSETS_SHOW_FAVORITES_ONLY),
        ),
    ),
)
