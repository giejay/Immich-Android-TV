package nl.giejay.android.tv.immich.settings

import android.content.Context
import androidx.navigation.NavController
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.shared.prefs.Pref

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
        pref?.onClick(context, navController)
    }
}
