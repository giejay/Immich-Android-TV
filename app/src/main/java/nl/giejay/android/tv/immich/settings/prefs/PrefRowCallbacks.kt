package nl.giejay.android.tv.immich.settings.prefs

/** Callbacks a rendered pref row can raise; the pane forwards them to the hub. */
data class PrefRowCallbacks(
    val onToggle: (String) -> Unit,
    val onToggleChoice: (String) -> Unit,
    val onSelectChoice: (key: String, value: String) -> Unit,
    val onStep: (key: String, delta: Int) -> Unit,
    val onOpenLink: (String) -> Unit,
    val onRunAction: (String) -> Unit,
)
