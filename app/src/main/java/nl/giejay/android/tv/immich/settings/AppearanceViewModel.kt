package nl.giejay.android.tv.immich.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import nl.giejay.android.tv.immich.home.HomeLayoutDefaults
import nl.giejay.android.tv.immich.home.HomeLayoutStore
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.SHOW_HOME_OVERVIEW
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5000L

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val layoutStore: HomeLayoutStore,
) : ViewModel() {

    val uiState: StateFlow<AppearanceUiState> = observeAppearanceSettings(preferences, layoutStore)
        .map { settings ->
            AppearanceUiState(
                themeId = settings.themeId,
                accent = settings.accent,
                navPosition = settings.navPosition,
                sections = settings.layout,
                showHomeOverview = settings.showHomeOverview,
            )
        }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AppearanceUiState(
            themeId = preferences.get(APP_THEME),
            accent = preferences.get(ACCENT_COLOR),
            navPosition = preferences.get(NAV_POSITION),
            sections = HomeLayoutDefaults.defaultLayout(),
            showHomeOverview = preferences.get(SHOW_HOME_OVERVIEW),
        ),
    )

    fun onAction(action: AppearanceAction) {
        when (action) {
            is AppearanceAction.SelectTheme -> preferences.save(APP_THEME, action.themeId)
            is AppearanceAction.SelectAccent -> preferences.save(ACCENT_COLOR, action.accent)
            is AppearanceAction.SelectNavPosition -> preferences.save(NAV_POSITION, action.position)
            AppearanceAction.ToggleHomeOverview ->
                preferences.save(SHOW_HOME_OVERVIEW, !preferences.get(SHOW_HOME_OVERVIEW))
            is AppearanceAction.ToggleSection -> toggleSection(action.section)
            is AppearanceAction.MoveSectionUp -> moveSection(action.section, delta = -1)
            is AppearanceAction.MoveSectionDown -> moveSection(action.section, delta = 1)
            AppearanceAction.ResetHomeLayout -> {
                preferences.save(SHOW_HOME_OVERVIEW, SHOW_HOME_OVERVIEW.defaultValue)
                layoutStore.reset()
            }
        }
    }

    private fun toggleSection(section: HomeSection) {
        if (!section.canHide) return
        val updated = uiState.value.sections.map { item ->
            if (item.section == section) item.copy(visible = !item.visible) else item
        }
        layoutStore.save(updated)
    }

    private fun moveSection(section: HomeSection, delta: Int) {
        val current = uiState.value.sections.toMutableList()
        val index = current.indexOfFirst { it.section == section }
        val target = index + delta
        if (index < 0 || target !in current.indices) return
        val item = current.removeAt(index)
        current.add(target, item)
        layoutStore.save(current)
    }
}
