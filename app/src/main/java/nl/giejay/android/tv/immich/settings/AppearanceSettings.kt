package nl.giejay.android.tv.immich.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import nl.giejay.android.tv.immich.home.HomeLayoutStore
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SHOW_HOME_OVERVIEW
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ThemeId

data class AppearanceSettings(
    val themeId: ThemeId,
    val accent: AccentPreset,
    val navPosition: NavPosition,
    val layout: List<HomeSectionSetting>,
    val showHomeOverview: Boolean = true,
)

fun observeAppearanceSettings(
    preferences: AppPreferences,
    layoutStore: HomeLayoutStore,
): Flow<AppearanceSettings> = combine(
    preferences.observe(APP_THEME),
    preferences.observe(ACCENT_COLOR),
    preferences.observe(NAV_POSITION),
    layoutStore.observe(),
    preferences.observe(SHOW_HOME_OVERVIEW),
) { themeId, accent, navPosition, layout, showHomeOverview ->
    AppearanceSettings(
        themeId = themeId,
        accent = accent,
        navPosition = navPosition,
        layout = layout,
        showHomeOverview = showHomeOverview,
    )
}
