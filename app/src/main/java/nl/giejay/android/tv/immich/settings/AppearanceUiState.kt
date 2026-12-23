package nl.giejay.android.tv.immich.settings

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.home.HomeLayoutDefaults
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ThemeId

@Immutable
data class AppearanceUiState(
    val themeId: ThemeId = ThemeId.BENTO,
    val accent: AccentPreset = AccentPreset.INDIGO,
    val navPosition: NavPosition = NavPosition.LEFT,
    val sections: List<HomeSectionSetting> = HomeLayoutDefaults.defaultLayout(),
    val showHomeOverview: Boolean = true,
)

sealed interface AppearanceAction {
    data class SelectTheme(val themeId: ThemeId) : AppearanceAction
    data class SelectAccent(val accent: AccentPreset) : AppearanceAction
    data class SelectNavPosition(val position: NavPosition) : AppearanceAction
    data object ToggleHomeOverview : AppearanceAction
    data class ToggleSection(val section: HomeSection) : AppearanceAction
    data class MoveSectionUp(val section: HomeSection) : AppearanceAction
    data class MoveSectionDown(val section: HomeSection) : AppearanceAction
    data object ResetHomeLayout : AppearanceAction
}
