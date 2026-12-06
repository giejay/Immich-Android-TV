package nl.giejay.android.tv.immich.settings

import android.content.Context
import androidx.navigation.NavController
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.people.PeopleFragmentDirections
import nl.giejay.android.tv.immich.shared.prefs.CHANNEL_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.EXCLUDE_ASSETS_IN_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.Pref
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE

/** Opens what lives outside the settings hub: other screens and the prefs' own click actions. */
class SettingsHubNavigator(
    private val context: Context,
    private val navController: NavController,
) {
    fun launch(category: SettingsCategory) {
        when (category) {
            SettingsCategory.SERVER -> navController.navigate(HomeFragmentDirections.actionGlobalSignInFragment())
            SettingsCategory.OVERLAY -> navController.navigate(
                HomeFragmentDirections.actionGlobalToSettingsDialog(
                    SettingsDialogFragment.TYPE_OVERLAY_EDITOR,
                    fullscreen = true,
                ),
            )
            SettingsCategory.DONATE -> navController.navigate(HomeFragmentDirections.actionHomeToDonate())
            else -> Unit
        }
    }

    fun runPrefAction(pref: Pref<*, *, *>?) {
        // Pickers opened from the inline settings hub stay on the back stack above HomeFragment;
        // passing an empty returnTo stops their onDestroyView from spawning a legacy Leanback dialog.
        when (pref) {
            SCREENSAVER_ALBUMS -> openAlbumPicker(SelectionType.SET_SCREENSAVER)
            CHANNEL_ALBUMS -> openAlbumPicker(SelectionType.SET_CHANNEL_ALBUMS)
            EXCLUDE_ASSETS_IN_ALBUM -> openAlbumPicker(SelectionType.EXCLUDED_ALBUMS)
            SCREENSAVER_PEOPLE -> navController.navigate(
                PeopleFragmentDirections.actionGlobalPeopleFragment(
                    selectionMode = true,
                    selectionType = SelectionType.SET_SCREENSAVER.name,
                    returnTo = "",
                ),
            )
            else -> pref?.onClick(context, navController)
        }
    }

    private fun openAlbumPicker(selectionType: SelectionType) {
        navController.navigate(
            AlbumFragmentDirections.actionGlobalAlbumFragment(
                selectionMode = true,
                selectionType = selectionType.name,
                returnTo = "",
            ),
        )
    }
}
