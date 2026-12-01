@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import androidx.navigation.NavController
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.homescreenchannels.HomeScreenChannelManager

data object ENABLE_HOME_SCREEN_CHANNELS : BooleanPref(
    defaultValue = true,
    titleRes = R.string.enable_home_screen_channels,
    summaryRes = R.string.enable_home_screen_channels_desc,
)

data object CHANNEL_ALBUMS : StringSetPref(
    defaultValue = emptySet(),
    titleRes = R.string.set_albums_home_screen_channels,
    summaryRes = R.string.set_albums_home_screen_channels_desc,
) {
    override fun onClick(context: Context, controller: NavController): Boolean {
        controller.navigate(
            AlbumFragmentDirections.actionGlobalAlbumFragment(
                true,
                SelectionType.SET_CHANNEL_ALBUMS.toString(),
                "home_screen_channels",
            ),
        )
        return true
    }
}

data object CHANNEL_REFRESH_NOW : ActionPref(
    keyOverride = null,
    titleRes = R.string.home_screen_channels_refresh_now,
    summaryRes = R.string.home_screen_channels_refresh_now_desc,
    onClick = { _, _ ->
        HomeScreenChannelManager.scheduleRefresh("manual")
        true
    },
)
