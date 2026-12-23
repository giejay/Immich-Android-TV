@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeLayoutConfig
import nl.giejay.android.tv.immich.home.HomeLayoutDefaults
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ThemeId

@Serializable
enum class NavPosition(@StringRes override val titleRes: Int) : EnumWithTitle {
    LEFT(R.string.nav_position_left),
    TOP(R.string.nav_position_top),
    RIGHT(R.string.nav_position_right),
}

data object APP_THEME : EnumByTitlePref<ThemeId>(
    defaultValue = ThemeId.BENTO,
    titleRes = R.string.appearance_theme,
    summaryRes = R.string.appearance_theme,
) {
    override fun fromPrefValue(prefValue: String): ThemeId =
        ThemeId.entries.firstOrNull { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<ThemeId> = ThemeId.entries.toTypedArray()
}

data object ACCENT_COLOR : EnumByTitlePref<AccentPreset>(
    defaultValue = AccentPreset.INDIGO,
    titleRes = R.string.appearance_accent,
    summaryRes = R.string.appearance_accent,
) {
    override fun fromPrefValue(prefValue: String): AccentPreset =
        AccentPreset.entries.firstOrNull { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<AccentPreset> = AccentPreset.entries.toTypedArray()
}

data object NAV_POSITION : EnumByTitlePref<NavPosition>(
    defaultValue = NavPosition.LEFT,
    titleRes = R.string.appearance_nav_position,
    summaryRes = R.string.appearance_nav_position,
) {
    override fun fromPrefValue(prefValue: String): NavPosition =
        NavPosition.entries.firstOrNull { it.name == prefValue } ?: defaultValue

    override fun getEnumEntries(): Array<NavPosition> = NavPosition.entries.toTypedArray()
}

data object SHOW_HOME_OVERVIEW : BooleanPref(
    defaultValue = true,
    titleRes = R.string.home_overview,
    summaryRes = R.string.home_overview,
)

data object HOME_LAYOUT : JsonPref<HomeLayoutConfig>(
    defaultValue = HomeLayoutConfig(
        sections = HomeLayoutDefaults.defaultLayout(),
        migratedFromLegacy = false,
    ),
    serializer = HomeLayoutConfig.serializer(),
    titleRes = R.string.appearance_home_sections,
    summaryRes = R.string.appearance_home_sections,
)
