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

private const val BENTO_BG = 0xFF0B0D10
private const val BENTO_SURFACE = 0xFF15191F
private const val BENTO_SURFACE_RAISED = 0xFF1A1F27
private const val BENTO_SURFACE_VARIANT = 0xFF232932
private const val BENTO_ON_SURFACE = 0xFFF2F4F7
private const val BENTO_MUTED = 0xFF8A94A6
private const val BENTO_BORDER = 0xFF2A313B
private const val BENTO_DANGER = 0xFFEF4444
private const val BENTO_SCRIM = 0xCC000000
private const val BENTO_FOCUS_SCALE = 1.02f
private const val PILL_PERCENT = 50

object BentoTheme {

    fun tokens(accent: AccentPreset = AccentPreset.INDIGO): ThemeTokens = ThemeTokens(
        colors = ThemeColors(
            background = Color(BENTO_BG),
            surface = Color(BENTO_SURFACE),
            surfaceRaised = Color(BENTO_SURFACE_RAISED),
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
            hero = TextStyle(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            display = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            title = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            subtitle = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
            body = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
            label = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
            caption = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
        ),
        shapes = ThemeShapes(
            card = RoundedCornerShape(12.dp),
            tile = RoundedCornerShape(14.dp),
            // The Bento design uses `border-radius: 999px` for every chip and filter.
            chip = RoundedCornerShape(PILL_PERCENT),
            pill = RoundedCornerShape(PILL_PERCENT),
            dialog = RoundedCornerShape(16.dp),
            row = RoundedCornerShape(9.dp),
        ),
        spacing = ThemeSpacing(
            xxs = 4.dp,
            xs = 6.dp,
            sm = 10.dp,
            md = 14.dp,
            lg = 18.dp,
            xl = 24.dp,
            screenHorizontal = 32.dp,
            screenVertical = 20.dp,
            contentStart = 20.dp,
            contentEnd = 32.dp,
            gridGap = 10.dp,
        ),
        focus = FocusStyle(
            kind = FocusStyleKind.RING,
            focusedScale = BENTO_FOCUS_SCALE,
            borderWidth = 2.dp,
        ),
    )

    fun create(
        accent: AccentPreset = AccentPreset.INDIGO,
        homeRenderer: HomeRenderer = BentoHomeRenderer,
    ): AppTheme = AppTheme(
        id = ThemeId.BENTO,
        tokens = tokens(accent),
        components = DefaultThemeComponents,
        home = homeRenderer,
    )
}
