package nl.giejay.mediaslider.plugin

/** Callbacks connecting [ControlsOverlayPlugin] actions to app-level navigation and persistence. */
data class ControlsOverlayCallbacks(
    val allowFavorite: Boolean = true,
    val allowDetails: Boolean = true,
    val allowOverlayEditor: Boolean = true,
    val showProgressBar: Boolean = true,
    val openOnCenterKey: Boolean = true,
    val toggleOnUpDown: Boolean = false,
    val onIntervalChanged: (seconds: Int) -> Unit = {},
    val onOpenDetails: () -> Unit = {},
    val onOpenOverlay: () -> Unit = {},
    val onToggleFavorite: (assetId: String, newValue: Boolean) -> Unit = { _, _ -> },
)

/** Cycles slide interval presets in a predictable D-pad order. */
internal object ControlsIntervalCycler {
    val PRESETS: List<Int> = listOf(3, 5, 8, 10, 15, 30)

    fun nextInterval(currentSeconds: Int): Int {
        val index = PRESETS.indexOfFirst { it > currentSeconds }
        return if (index >= 0) PRESETS[index] else PRESETS.first()
    }
}
