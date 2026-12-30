package nl.giejay.android.tv.immich.overlay

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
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
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import javax.inject.Inject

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
            is OverlayEditorAction.RemoveField -> updateLayout { it.withoutField(action.type) }
            is OverlayEditorAction.MoveField -> moveField(action.type, action.delta)
            is OverlayEditorAction.CycleFieldSize -> updateField(action.type) {
                // Each press picks the next larger size; after the largest it starts at the smallest again.
                val sizes = FieldSize.entries
                it.copy(size = sizes[(it.size.ordinal + 1) % sizes.size])
            }
            is OverlayEditorAction.ToggleFieldBold -> updateField(action.type) { it.copy(bold = !it.bold) }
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
            val cleaned = current.withoutField(type)
            val updatedZone = cleaned.fieldsIn(zone) + OverlayField(type, FieldSize.defaultFor(type))
            cleaned.copy(zones = cleaned.zones + (zone to updatedZone))
        }
    }

    private fun moveField(type: MetaDataType, delta: Int) {
        val zone = _uiState.value.selectedZone
        updateLayout { current ->
            val fields = current.fieldsIn(zone)
            val index = fields.indexOfFirst { it.type == type }
            val targetIndex = index + delta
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

    private fun updateField(type: MetaDataType, transform: (OverlayField) -> OverlayField) {
        updateLayout { current ->
            val updatedZones = current.zones.mapValues { (_, fields) ->
                fields.map { field -> if (field.type == type) transform(field) else field }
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
