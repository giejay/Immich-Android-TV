package nl.giejay.android.tv.immich.settings

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.settings.prefs.PrefSection
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.shared.prefs.SlideshowTransition

@Immutable
data class SettingsHubUiState(
    val selected: SettingsCategory = SettingsCategory.APPEARANCE,
    /** Pref screens open in the pane, root first. Empty for categories that are not pref trees. */
    val screenStack: List<PrefScreen> = emptyList(),
    val expandedKey: String? = null,
    val sections: List<PrefSection> = emptyList(),
    val focusRequest: PaneFocusRequest? = null,
    /** Slideshow transition preset, derived from the slide-animation and zoom prefs. */
    val slideshowTransition: SlideshowTransition = SlideshowTransition.SLIDE,
) {
    val currentScreen: PrefScreen? get() = screenStack.lastOrNull()

    /** Back closes an expanded choice or a sub-screen before it leaves the settings pane. */
    val handlesBack: Boolean get() = expandedKey != null || screenStack.size > 1
}

/**
 * Asks the pane to move focus after its content changed: to the row with [key], or to the first
 * row when [key] is null. [id] increases with every request so repeating a key still fires.
 */
@Immutable
data class PaneFocusRequest(val key: String?, val id: Int)

/** Key of the option row for [value] inside the expanded choice [choiceKey]. */
fun choiceOptionKey(choiceKey: String, value: String): String = "$choiceKey=$value"

sealed interface SettingsHubAction {
    data class SelectCategory(val category: SettingsCategory) : SettingsHubAction
    data class OpenLink(val key: String) : SettingsHubAction
    data class ToggleChoice(val key: String) : SettingsHubAction
    data class SelectChoice(val key: String, val value: String) : SettingsHubAction
    data class Toggle(val key: String) : SettingsHubAction
    data class Step(val key: String, val delta: Int) : SettingsHubAction
    data class SetSlideshowTransition(val transition: SlideshowTransition) : SettingsHubAction
    data object Back : SettingsHubAction

    /** Re-reads values, e.g. after returning from an album picker. */
    data object Refresh : SettingsHubAction
}
