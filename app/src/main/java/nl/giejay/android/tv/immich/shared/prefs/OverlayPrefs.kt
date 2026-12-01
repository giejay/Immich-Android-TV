@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import android.content.SharedPreferences
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.overlay.OverlayLayoutMigration
import nl.giejay.mediaslider.overlay.OverlayLayout

data object SLIDER_OVERLAY_LAYOUT : JsonPref<OverlayLayout>(
    defaultValue = OverlayLayoutMigration.defaultViewerLayout(),
    serializer = OverlayLayout.serializer(),
) {
    override fun migrate(sharedPreferences: SharedPreferences): OverlayLayout =
        OverlayLayoutMigration.migrateViewer(sharedPreferences)
}

data object SCREENSAVER_OVERLAY_LAYOUT : JsonPref<OverlayLayout>(
    defaultValue = OverlayLayoutMigration.defaultScreensaverLayout(),
    serializer = OverlayLayout.serializer(),
) {
    override fun migrate(sharedPreferences: SharedPreferences): OverlayLayout =
        OverlayLayoutMigration.migrateScreensaver(sharedPreferences)
}

data object SCREENSAVER_USES_SLIDER_OVERLAY : BooleanPref(
    defaultValue = false,
    titleRes = R.string.screensaver_uses_slider_overlay,
    summaryRes = R.string.screensaver_uses_slider_overlay_desc,
)
