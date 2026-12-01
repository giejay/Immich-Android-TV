package nl.giejay.android.tv.immich.screensaver

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.EnumWithTitle

enum class ScreenSaverType(@StringRes override val titleRes: Int) : EnumWithTitle {
    ALBUMS(R.string.albums),
    RANDOM(R.string.random),
    RECENT(R.string.recent),
    SIMILAR_TIME_PERIOD(R.string.seasonal),
    PEOPLE(R.string.people),
}
