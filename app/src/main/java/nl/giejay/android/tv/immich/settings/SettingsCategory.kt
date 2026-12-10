package nl.giejay.android.tv.immich.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.DebugPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.HomeScreenChannelsPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ScreensaverPrefScreen
import nl.giejay.android.tv.immich.shared.prefs.ViewPrefScreen

/** Where a settings category's content lives. */
sealed interface SettingsContent {
    /** The appearance and home-menu editor, shown in the settings pane. */
    data object Appearance : SettingsContent

    /** A pref tree rendered in the settings pane. */
    data class Prefs(val screen: PrefScreen) : SettingsContent

    /** A separate full screen (sign-in, overlay editor, donate) opened on click. */
    data object Launch : SettingsContent
}

/** Settings hub categories; [name] is used in test tags and must stay stable. */
enum class SettingsCategory(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
    val content: SettingsContent,
) {
    SERVER(R.string.settings_category_server, R.drawable.ic_bento_server, SettingsContent.Launch),
    APPEARANCE(R.string.settings_category_appearance, R.drawable.ic_bento_home, SettingsContent.Appearance),
    VIEW(R.string.settings_category_view, R.drawable.ic_bento_view, SettingsContent.Prefs(ViewPrefScreen)),
    OVERLAY(R.string.settings_category_overlay, R.drawable.ic_bento_overlay, SettingsContent.Launch),
    SCREENSAVER(
        R.string.settings_category_screensaver,
        R.drawable.ic_bento_screensaver,
        SettingsContent.Prefs(ScreensaverPrefScreen),
    ),
    CHANNELS(
        R.string.settings_category_channels,
        R.drawable.ic_bento_albums,
        SettingsContent.Prefs(HomeScreenChannelsPrefScreen),
    ),
    DEBUG(R.string.settings_category_debug, R.drawable.ic_bento_debug, SettingsContent.Prefs(DebugPrefScreen)),
    DONATE(R.string.donate, R.drawable.ic_bento_play, SettingsContent.Launch),
    ;

    /** Shown in the pane when focused; a [SettingsContent.Launch] category only acts on click. */
    val showsInPane: Boolean get() = content != SettingsContent.Launch
}
