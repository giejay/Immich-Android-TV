package nl.giejay.android.tv.immich.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import nl.giejay.android.tv.immich.settings.prefs.PrefRow
import nl.giejay.android.tv.immich.settings.prefs.saveStoredValue
import nl.giejay.android.tv.immich.settings.prefs.toSections
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.BooleanPref
import nl.giejay.android.tv.immich.shared.prefs.IntSeekbarPref
import nl.giejay.android.tv.immich.shared.prefs.Pref
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ANIMATE_ASSET_SLIDE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ZOOM_EFFECT
import nl.giejay.android.tv.immich.shared.prefs.SlideshowTransition
import javax.inject.Inject

/** State of the settings hub: which category is shown and where the pane is in its pref tree. */
@HiltViewModel
class SettingsHubViewModel @Inject constructor(
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsHubUiState())
    val uiState: StateFlow<SettingsHubUiState> = _uiState.asStateFlow()
    private val focusIds = PaneFocusIds()
    private val currentRows: List<PrefRow> get() = _uiState.value.sections.flatMap { it.rows }

    init {
        publish { it }
    }

    /** The pref behind [key] on the screen currently shown, for actions the host must run. */
    fun prefFor(key: String): Pref<*, *, *>? = _uiState.value.currentScreen?.findByKey(key)

    fun onAction(action: SettingsHubAction) {
        when (action) {
            is SettingsHubAction.SelectCategory -> selectCategory(action.category)
            is SettingsHubAction.OpenLink -> openLink(action.key)
            is SettingsHubAction.ToggleChoice -> toggleChoice(action.key)
            is SettingsHubAction.SelectChoice -> selectChoice(action.key, action.value)
            is SettingsHubAction.Toggle -> toggle(action.key)
            is SettingsHubAction.Step -> step(action.key, action.delta)
            is SettingsHubAction.SetSlideshowTransition -> setSlideshowTransition(action.transition)
            SettingsHubAction.Back -> back()
            SettingsHubAction.Refresh -> publish { it }
        }
    }

    private fun selectCategory(category: SettingsCategory) {
        if (!category.showsInPane || category == _uiState.value.selected) return
        val root = (category.content as? SettingsContent.Prefs)?.screen
        publish { SettingsHubUiState(selected = category, screenStack = listOfNotNull(root)) }
    }

    private fun openLink(key: String) {
        val link = currentRows.filterIsInstance<PrefRow.Link>().firstOrNull { it.key == key } ?: return
        publish {
            it.copy(screenStack = it.screenStack + link.target, expandedKey = null, focusRequest = focusIds.next(null))
        }
    }

    private fun toggleChoice(key: String) {
        val choice = currentRows.filterIsInstance<PrefRow.Choice>().firstOrNull { it.key == key } ?: return
        publish { state ->
            if (state.expandedKey == key) {
                state.copy(expandedKey = null, focusRequest = focusIds.next(key))
            } else {
                state.copy(expandedKey = key, focusRequest = focusIds.next(choiceOptionKey(key, choice.selectedValue)))
            }
        }
    }

    private fun selectChoice(key: String, value: String) {
        val pref = prefFor(key) ?: return
        saveStoredValue(pref, value, preferences)
        publish { it.copy(expandedKey = null, focusRequest = focusIds.next(key)) }
    }

    private fun toggle(key: String) {
        val pref = prefFor(key) as? BooleanPref ?: return
        preferences.save(pref, !preferences.get(pref))
        publish { it }
    }

    private fun step(key: String, delta: Int) {
        val pref = prefFor(key) as? IntSeekbarPref ?: return
        val row = currentRows.filterIsInstance<PrefRow.Stepper>().firstOrNull { it.key == key } ?: return
        preferences.save(pref, (row.value + delta * row.step).coerceIn(row.min, row.max))
        publish { it }
    }

    /**
     * The transition preset is a friendly front for two motion prefs: the slide animation and the
     * zoom (Ken Burns) effect. Selecting a preset writes those, so the Effects sub-screen agrees.
     */
    private fun setSlideshowTransition(transition: SlideshowTransition) {
        preferences.save(SCREENSAVER_ANIMATE_ASSET_SLIDE, transition == SlideshowTransition.SLIDE)
        when (transition) {
            SlideshowTransition.FADE -> preferences.save(SLIDER_ZOOM_EFFECT, 0)
            SlideshowTransition.KEN_BURNS ->
                preferences.save(SLIDER_ZOOM_EFFECT, SlideshowTransition.KEN_BURNS_ZOOM_PERCENT)
            SlideshowTransition.SLIDE -> Unit
        }
        publish { it }
    }

    private fun back() {
        val state = _uiState.value
        when {
            state.expandedKey != null -> publish {
                it.copy(expandedKey = null, focusRequest = focusIds.next(state.expandedKey))
            }
            state.screenStack.size > 1 -> publish {
                it.copy(
                    screenStack = it.screenStack.dropLast(1),
                    focusRequest = focusIds.next(state.currentScreen?.key),
                )
            }
        }
    }

    /** Applies [change] and re-reads every row's value from preferences. */
    private fun publish(change: (SettingsHubUiState) -> SettingsHubUiState) {
        _uiState.update { current ->
            val next = change(current)
            next.copy(
                sections = next.currentScreen?.toSections(preferences, next.expandedKey).orEmpty(),
                slideshowTransition = SlideshowTransition.of(
                    slideAnimation = preferences.get(SCREENSAVER_ANIMATE_ASSET_SLIDE),
                    zoomPercent = preferences.get(SLIDER_ZOOM_EFFECT),
                ),
            )
        }
    }
}

/** Hands out the increasing ids the pane watches to move focus to a specific row. */
private class PaneFocusIds {
    private var lastId = 0

    fun next(key: String?): PaneFocusRequest = PaneFocusRequest(key, ++lastId)
}
