package nl.giejay.android.tv.immich.overlay

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.JsonPref
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_OVERLAY_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_USES_SLIDER_OVERLAY
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_OVERLAY_LAYOUT
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout

@HiltViewModel
class OverlayEditorViewModel @Inject constructor(
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OverlayEditorUiState())
    val uiState: StateFlow<OverlayEditorUiState> = _uiState.asStateFlow()

    private var initialized = false

    fun initialize(initialScreen: MetaDataScreen) {
        if (initialized) return
        initialized = true
        loadScreen(initialScreen)
    }

    fun onAction(action: OverlayEditorAction) {
        when (action) {
            is OverlayEditorAction.SelectScreen -> loadScreen(action.screen)
            is OverlayEditorAction.SelectZone -> _uiState.update { it.copy(selectedZone = action.zone) }
            is OverlayEditorAction.AddField -> addField(action.type)
            is OverlayEditorAction.RemoveField -> updateLayout { it.withoutField(action.field) }
            is OverlayEditorAction.MoveField -> moveField(action.field, action.delta)
            is OverlayEditorAction.UpdateField -> updateField(action.field)
            is OverlayEditorAction.SetTextScale -> updateLayout { it.copy(textScale = action.scale) }
            is OverlayEditorAction.SetTextBrightness -> updateLayout { it.copy(textBrightness = action.brightness) }
            is OverlayEditorAction.SetReadability -> updateLayout { it.copy(readability = action.readability) }
            is OverlayEditorAction.SetVisibility -> updateLayout { it.copy(visibility = action.visibility) }
            is OverlayEditorAction.SetScreensaverUsesSliderOverlay -> toggleScreensaverReuse(action.enabled)
            OverlayEditorAction.ResetToDefaults -> resetDefaults()
        }
    }

    private fun loadScreen(screen: MetaDataScreen) {
        val layout = preferences.get(prefFor(screen))
        val reuseSlider = preferences.get(SCREENSAVER_USES_SLIDER_OVERLAY)
        _uiState.update {
            it.copy(
                screen = screen,
                layout = layout,
                screensaverUsesSliderOverlay = reuseSlider,
            )
        }
    }

    private fun addField(type: MetaDataType) {
        val zone = _uiState.value.selectedZone
        updateLayout { current ->
            val field = if (type == MetaDataType.SPACER) current.newSpacer() else OverlayField(type)
            // A field can be in one zone only, so adding it here takes it out of the zone it was in.
            // A new spacer has a key that no other field has, so nothing is taken out for it.
            val cleaned = current.withoutField(field)
            val updatedZone = cleaned.fieldsIn(zone) + field
            cleaned.copy(zones = cleaned.zones + (zone to updatedZone))
        }
    }

    private fun moveField(field: OverlayField, delta: Int) {
        val zone = _uiState.value.selectedZone
        updateLayout { current ->
            val fields = current.fieldsIn(zone)
            val index = fields.indexOfFirst { it.key == field.key }
            val targetIndex = index + delta
            // Nothing changes when the first field is moved up or the last one down.
            if (index !in fields.indices || targetIndex !in fields.indices) {
                current
            } else {
                val reordered = fields.toMutableList().apply {
                    val moved = removeAt(index)
                    add(targetIndex, moved)
                }
                current.copy(zones = current.zones + (zone to reordered))
            }
        }
    }

    /** Replaces the field with the same key. A key occurs once in a layout, so this can look in all zones. */
    private fun updateField(updated: OverlayField) {
        updateLayout { current ->
            val updatedZones = current.zones.mapValues { (_, fields) ->
                fields.map { field -> if (field.key == updated.key) updated else field }
            }
            current.copy(zones = updatedZones)
        }
    }

    private fun toggleScreensaverReuse(enabled: Boolean) {
        preferences.save(SCREENSAVER_USES_SLIDER_OVERLAY, enabled)
        _uiState.update { it.copy(screensaverUsesSliderOverlay = enabled) }
    }

    private fun resetDefaults() {
        val defaults = when (_uiState.value.screen) {
            MetaDataScreen.VIEWER -> OverlayLayoutMigration.defaultViewerLayout()
            MetaDataScreen.SCREENSAVER -> OverlayLayoutMigration.defaultScreensaverLayout()
        }
        updateLayout { defaults }
    }

    private fun updateLayout(transform: (OverlayLayout) -> OverlayLayout) {
        val state = _uiState.value
        val updated = transform(state.layout)
        preferences.save(prefFor(state.screen), updated)
        _uiState.update { it.copy(layout = updated) }
    }
}

private fun prefFor(screen: MetaDataScreen): JsonPref<OverlayLayout> = when (screen) {
    MetaDataScreen.VIEWER -> SLIDER_OVERLAY_LAYOUT
    MetaDataScreen.SCREENSAVER -> SCREENSAVER_OVERLAY_LAYOUT
}
