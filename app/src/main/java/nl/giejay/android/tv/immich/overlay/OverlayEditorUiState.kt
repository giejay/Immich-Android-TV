package nl.giejay.android.tv.immich.overlay

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextBrightness
import nl.giejay.mediaslider.overlay.TextScale

data class OverlayEditorUiState(
    val screen: MetaDataScreen = MetaDataScreen.VIEWER,
    val layout: OverlayLayout = OverlayLayout(),
    val selectedZone: OverlayZone = OverlayZone.BOTTOM_RIGHT,
    val screensaverUsesSliderOverlay: Boolean = false,
) {
    val fieldsInSelectedZone: List<OverlayField>
        get() = layout.fieldsIn(selectedZone)

    val availableFieldTypes: List<MetaDataType>
        get() {
            val usedTypes = layout.zones.values.flatten().mapTo(mutableSetOf()) { it.type }
            return MetaDataType.entries.filter { it !in usedTypes }
        }
}

sealed interface OverlayEditorAction {
    data class SelectScreen(val screen: MetaDataScreen) : OverlayEditorAction
    data class SelectZone(val zone: OverlayZone) : OverlayEditorAction
    data class AddField(val type: MetaDataType) : OverlayEditorAction
    data class RemoveField(val type: MetaDataType) : OverlayEditorAction
    data class MoveField(val type: MetaDataType, val delta: Int) : OverlayEditorAction
    data class CycleFieldSize(val type: MetaDataType) : OverlayEditorAction
    data class ToggleFieldBold(val type: MetaDataType) : OverlayEditorAction
    data class SetTextScale(val scale: TextScale) : OverlayEditorAction
    data class SetTextBrightness(val brightness: TextBrightness) : OverlayEditorAction
    data class SetReadability(val readability: Readability) : OverlayEditorAction
    data class SetVisibility(val visibility: OverlayVisibility) : OverlayEditorAction
    data class SetScreensaverUsesSliderOverlay(val enabled: Boolean) : OverlayEditorAction
    data object ResetToDefaults : OverlayEditorAction
}

@StringRes
fun OverlayZone.labelRes(): Int = when (this) {
    OverlayZone.TOP_LEFT -> R.string.overlay_zone_top_left
    OverlayZone.TOP_RIGHT -> R.string.overlay_zone_top_right
    OverlayZone.BOTTOM_LEFT -> R.string.overlay_zone_bottom_left
    OverlayZone.BOTTOM_CENTER -> R.string.overlay_zone_bottom_center
    OverlayZone.BOTTOM_RIGHT -> R.string.overlay_zone_bottom_right
}

@StringRes
fun FieldSize.labelRes(): Int = when (this) {
    FieldSize.SMALL -> R.string.overlay_size_small
    FieldSize.MEDIUM -> R.string.overlay_size_medium
    FieldSize.LARGE -> R.string.overlay_size_large
    FieldSize.HEADLINE -> R.string.overlay_size_headline
}

@StringRes
fun TextScale.labelRes(): Int = when (this) {
    TextScale.S -> R.string.overlay_scale_small
    TextScale.M -> R.string.overlay_scale_medium
    TextScale.L -> R.string.overlay_scale_large
    TextScale.XL -> R.string.overlay_scale_xlarge
}

@StringRes
fun MetaDataScreen.labelRes(): Int = when (this) {
    MetaDataScreen.VIEWER -> R.string.overlay_target_slideshow
    MetaDataScreen.SCREENSAVER -> R.string.overlay_target_screensaver
}

@StringRes
fun Readability.labelRes(): Int = when (this) {
    Readability.SHADOW -> R.string.overlay_readability_shadow
    Readability.GLASS -> R.string.overlay_readability_glass
    Readability.NONE -> R.string.overlay_readability_none
}

@StringRes
fun OverlayVisibility.labelRes(): Int = when (this) {
    OverlayVisibility.ALWAYS -> R.string.overlay_visibility_always
    OverlayVisibility.ON_PAUSE -> R.string.overlay_visibility_on_pause
    OverlayVisibility.NEVER -> R.string.overlay_visibility_never
}
