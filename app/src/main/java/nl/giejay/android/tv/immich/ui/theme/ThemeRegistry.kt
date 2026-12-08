package nl.giejay.android.tv.immich.ui.theme

import nl.giejay.android.tv.immich.ui.theme.bento.BentoTheme

object ThemeRegistry {

    private var customRenderers: Map<ThemeId, (AccentPreset) -> AppTheme> = emptyMap()

    fun register(id: ThemeId, builder: (AccentPreset) -> AppTheme) {
        customRenderers = customRenderers + (id to builder)
    }

    fun resolve(
        themeId: ThemeId = ThemeId.BENTO,
        accent: AccentPreset = AccentPreset.INDIGO,
    ): AppTheme = customRenderers[themeId]?.invoke(accent) ?: BentoTheme.create(accent = accent)
}
