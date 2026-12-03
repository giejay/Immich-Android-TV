@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.navigation.NavController
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.album.AlbumFragmentDirections
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.people.PeopleFragmentDirections
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.settings.SettingsDialogFragment

private const val SCREENSAVER_SETTINGS_ACTION = "android.settings.DREAM_SETTINGS"
private const val DEFAULT_SCREENSAVER_INTERVAL_SECONDS = 3

data object SCREENSAVER_SET : ActionPref(
    keyOverride = null,
    titleRes = R.string.screensaver_set,
    summaryRes = R.string.screensaver_set,
    onClick = { context, _ ->
        if (hasUnconfiguredScreensaverAlbums()) {
            Toast.makeText(
                context,
                context.getString(R.string.screensaver_set_select_albums_first),
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            startScreenSaverIntent(context)
        }
        true
    },
)

data object SCREENSAVER_START_NOW : ActionPref(
    keyOverride = "screensaver_start_now",
    titleRes = R.string.screensaver_start_now,
    summaryRes = R.string.screensaver_start_now_desc,
    onClick = { context, navController ->
        if (hasUnconfiguredScreensaverAlbums()) {
            Toast.makeText(
                context,
                context.getString(R.string.screensaver_set_select_albums_first),
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            navController.navigate(R.id.action_global_screensaver_preview)
        }
        true
    },
)

private fun hasUnconfiguredScreensaverAlbums(): Boolean =
    PreferenceManager.get(SCREENSAVER_TYPE) == ScreenSaverType.ALBUMS &&
        PreferenceManager.get(SCREENSAVER_ALBUMS).isEmpty()

private fun startScreenSaverIntent(context: Context) {
    // Check if the daydream intent is available - some devices (e.g. Nvidia Shield) do not support it.
    var intent = Intent(SCREENSAVER_SETTINGS_ACTION)
    if (!intentAvailable(intent, context)) {
        intent = Intent(Intent.ACTION_MAIN).setClassName(
            "com.android.tv.settings",
            "com.android.tv.settings.device.display.daydream.DaydreamActivity",
        )
        if (!intentAvailable(intent, context) || Build.MANUFACTURER == "Google") {
            val inflater = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
            val view: View = inflater.inflate(R.layout.screensaver_adb, null)
            val dialog = AlertDialog.Builder(context)
                .setTitle(R.string.screensaver_not_possible_title)
                .create()
            dialog.setView(view)
            dialog.setButton(AlertDialog.BUTTON_NEGATIVE, context.getString(R.string.close)) { d, _ ->
                d.dismiss()
            }
            dialog.show()
            return
        }
    }
    context.startActivity(intent)
}

private fun intentAvailable(intent: Intent, context: Context): Boolean =
    context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()

data object SCREENSAVER_INTERVAL : IntListPref(
    defaultValue = DEFAULT_SCREENSAVER_INTERVAL_SECONDS,
    titleRes = R.string.interval,
    summaryRes = R.string.screensaver_interval_desc,
    titlesResourceId = R.array.interval_titles,
    valuesResourceId = R.array.interval_values,
)

data object SCREENSAVER_SHOW_DESCRIPTION : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_description,
    summaryRes = R.string.show_description_screensaver,
)

data object SCREENSAVER_SHOW_ALBUM_NAME : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_album_name,
    summaryRes = R.string.show_album_name_desc,
)

data object SCREENSAVER_SHOW_DATE : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_date,
    summaryRes = R.string.show_date_screensaver,
)

data object SCREENSAVER_SHOW_DATE_TOP_LEFT : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_date_top_left,
    summaryRes = R.string.show_date_top_left_screensaver_desc,
)

data object SCREENSAVER_SHOW_CLOCK : BooleanPref(
    defaultValue = true,
    titleRes = R.string.show_clock,
    summaryRes = R.string.show_clock_screensaver,
)

data object SCREENSAVER_ANIMATE_ASSET_SLIDE : BooleanPref(
    defaultValue = true,
    titleRes = R.string.slide_new_asset_in,
    summaryRes = R.string.slide_new_asset_in_desc,
)

data object SCREENSAVER_SHOW_FAVORITES_ONLY : BooleanPref(
    defaultValue = false,
    titleRes = R.string.show_favorites_only,
    summaryRes = R.string.show_favorites_only_desc,
)

data object SCREENSAVER_ALBUMS : StringSetPref(
    defaultValue = emptySet(),
    titleRes = R.string.set_albums_screensaver,
    summaryRes = R.string.set_albums_screensaver_desc,
) {
    override fun onClick(context: Context, controller: NavController): Boolean {
        controller.navigate(
            AlbumFragmentDirections.actionGlobalAlbumFragment(
                true,
                SelectionType.SET_SCREENSAVER.toString(),
                "screensaver",
            ),
        )
        return true
    }
}

data object SCREENSAVER_PEOPLE : StringSetPref(
    defaultValue = emptySet(),
    titleRes = R.string.set_people_screensaver,
    summaryRes = R.string.set_people_screensaver_desc,
) {
    override fun onClick(context: Context, controller: NavController): Boolean {
        controller.navigate(
            PeopleFragmentDirections.actionGlobalPeopleFragment(
                true,
                SelectionType.SET_SCREENSAVER.toString(),
                "screensaver",
            ),
        )
        return true
    }
}

data object SCREENSAVER_METADATA_CUSTOMIZER : ActionPref(
    keyOverride = null,
    titleRes = R.string.customize_metadata,
    summaryRes = R.string.configure_metadata_screensaver,
    onClick = { _, navController ->
        navController.navigate(
            AlbumFragmentDirections.actionGlobalToSettingsDialog(
                SettingsDialogFragment.TYPE_OVERLAY_EDITOR,
                screen = MetaDataScreen.SCREENSAVER,
                fullscreen = true,
            ),
        )
        true
    },
)

data object SCREENSAVER_INCLUDE_VIDEOS : BooleanPref(
    defaultValue = false,
    titleRes = R.string.include_videos,
    summaryRes = R.string.include_videos_screensaver,
)

data object SCREENSAVER_PLAY_SOUND : BooleanPref(
    defaultValue = false,
    titleRes = R.string.play_sound,
    summaryRes = R.string.play_sound_screensaver,
)

data object SCREENSAVER_TYPE : EnumByTitlePref<ScreenSaverType>(
    defaultValue = ScreenSaverType.RECENT,
    titleRes = R.string.screensaver_type,
    summaryRes = R.string.screensaver_type_desc,
) {
    override fun fromPrefValue(prefValue: String): ScreenSaverType =
        ScreenSaverType.entries.find { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<ScreenSaverType> =
        ScreenSaverType.entries.toTypedArray()
}
