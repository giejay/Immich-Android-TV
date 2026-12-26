package nl.giejay.android.tv.immich.home

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.ThemeId

@Immutable
data class HomeUiState(
    val themeId: ThemeId = ThemeId.BENTO,
    val accent: AccentPreset = AccentPreset.INDIGO,
    val navPosition: NavPosition = NavPosition.LEFT,
    val destinations: List<NavDestination> = emptyList(),
    val selectedDestinationId: String = HOME_OVERVIEW_ID,
    val sections: List<HomeSectionState> = emptyList(),
    val clockLabel: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val sessionRevoked: Boolean = false,
)
