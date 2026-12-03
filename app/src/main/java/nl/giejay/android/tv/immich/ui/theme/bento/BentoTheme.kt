package nl.giejay.android.tv.immich.ui.theme.bento

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.ui.components.DefaultThemeComponents
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.AppTheme
import nl.giejay.android.tv.immich.ui.theme.FocusStyle
import nl.giejay.android.tv.immich.ui.theme.FocusStyleKind
import nl.giejay.android.tv.immich.ui.theme.HomeRenderer
import nl.giejay.android.tv.immich.ui.theme.ThemeColors
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeShapes
import nl.giejay.android.tv.immich.ui.theme.ThemeSpacing
import nl.giejay.android.tv.immich.ui.theme.ThemeTokens
import nl.giejay.android.tv.immich.ui.theme.ThemeTypography

private const val BENTO_BG = 0xFF0B0E14
private const val BENTO_SURFACE = 0xFF151A24
private const val BENTO_SURFACE_VARIANT = 0xFF1E2636
private const val BENTO_ON_SURFACE = 0xFFF1F5F9
private const val BENTO_MUTED = 0xFF94A3B8
private const val BENTO_BORDER = 0xFF283244
private const val BENTO_DANGER = 0xFFEF4444
private const val BENTO_SCRIM = 0xCC0B0E14
private const val BENTO_FOCUS_SCALE = 1.03f
private const val PILL_PERCENT = 50

object BentoTheme {

    fun tokens(accent: AccentPreset = AccentPreset.INDIGO): ThemeTokens = ThemeTokens(
        colors = ThemeColors(
            background = Color(BENTO_BG),
            surface = Color(BENTO_SURFACE),
            surfaceVariant = Color(BENTO_SURFACE_VARIANT),
            onBackground = Color(BENTO_ON_SURFACE),
            onSurface = Color(BENTO_ON_SURFACE),
            muted = Color(BENTO_MUTED),
            accent = accent.accentColor,
            onAccent = accent.onAccentColor,
            border = Color(BENTO_BORDER),
            danger = Color(BENTO_DANGER),
            scrim = Color(BENTO_SCRIM),
        ),
        typography = ThemeTypography(
            hero = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
            display = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            title = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
            subtitle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            body = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
            label = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
            caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        ),
        shapes = ThemeShapes(
            card = RoundedCornerShape(16.dp),
            tile = RoundedCornerShape(20.dp),
            chip = RoundedCornerShape(10.dp),
            pill = RoundedCornerShape(PILL_PERCENT),
            dialog = RoundedCornerShape(24.dp),
        ),
        spacing = ThemeSpacing(),
        focus = FocusStyle(
            kind = FocusStyleKind.RING,
            focusedScale = BENTO_FOCUS_SCALE,
            borderWidth = 2.5.dp,
        ),
    )

    fun create(
        accent: AccentPreset = AccentPreset.INDIGO,
        homeRenderer: HomeRenderer = HomeRenderer { _, _, _ -> },
    ): AppTheme = AppTheme(
        id = ThemeId.BENTO,
        tokens = tokens(accent),
        components = DefaultThemeComponents,
        home = homeRenderer,
    )
}
