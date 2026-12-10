package nl.giejay.android.tv.immich.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.EnumWithTitle

private const val COLOR_INDIGO = 0xFFADC0FA
private const val COLOR_ON_INDIGO = 0xFF0B0D10
private const val COLOR_LIME = 0xFFC6F432
private const val COLOR_ON_LIME = 0xFF0B0D10
private const val COLOR_OCEAN = 0xFF38BDF8
private const val COLOR_ON_OCEAN = 0xFF082030
private const val COLOR_EMERALD = 0xFF34D399
private const val COLOR_ON_EMERALD = 0xFF06281E
private const val COLOR_AMBER = 0xFFFF9F6B
private const val COLOR_ON_AMBER = 0xFF0B0D10
private const val COLOR_ROSE = 0xFFFB7185
private const val COLOR_ON_ROSE = 0xFF2C0912
private const val COLOR_VIOLET = 0xFFD9A0F0
private const val COLOR_ON_VIOLET = 0xFF0B0D10
private const val COLOR_WHITE = 0xFFF2F4F7
private const val COLOR_ON_WHITE = 0xFF0B0D10
private const val DEFAULT_FOCUS_SCALE = 1.03f

@Serializable
enum class ThemeId(@StringRes override val titleRes: Int) : EnumWithTitle {
    BENTO(R.string.theme_bento),
    AMBIENT(R.string.theme_ambient),
    GALLERY(R.string.theme_gallery),
}

@Serializable
enum class AccentPreset(
    @StringRes override val titleRes: Int,
    val accentHex: Long,
    val onAccentHex: Long,
) : EnumWithTitle {
    INDIGO(R.string.accent_indigo, COLOR_INDIGO, COLOR_ON_INDIGO),
    LIME(R.string.accent_lime, COLOR_LIME, COLOR_ON_LIME),
    OCEAN(R.string.accent_ocean, COLOR_OCEAN, COLOR_ON_OCEAN),
    EMERALD(R.string.accent_emerald, COLOR_EMERALD, COLOR_ON_EMERALD),
    AMBER(R.string.accent_amber, COLOR_AMBER, COLOR_ON_AMBER),
    ROSE(R.string.accent_rose, COLOR_ROSE, COLOR_ON_ROSE),
    VIOLET(R.string.accent_violet, COLOR_VIOLET, COLOR_ON_VIOLET),
    WHITE(R.string.accent_white, COLOR_WHITE, COLOR_ON_WHITE),
    ;

    val accentColor: Color get() = Color(accentHex)
    val onAccentColor: Color get() = Color(onAccentHex)
}

enum class FocusStyleKind {
    RING,
    GLOW,
    OUTLINE,
}

@Immutable
data class FocusStyle(
    val kind: FocusStyleKind = FocusStyleKind.RING,
    val focusedScale: Float = DEFAULT_FOCUS_SCALE,
    val borderWidth: Dp = 2.5.dp,
)

@Immutable
data class ThemeColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val border: Color,
    val danger: Color,
    val scrim: Color,
    val surfaceRaised: Color = surface,
)

@Immutable
data class ThemeTypography(
    val hero: TextStyle,
    val display: TextStyle,
    val title: TextStyle,
    val subtitle: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

@Immutable
data class ThemeShapes(
    val card: RoundedCornerShape,
    val tile: RoundedCornerShape,
    val chip: RoundedCornerShape,
    val pill: RoundedCornerShape,
    val dialog: RoundedCornerShape,
    /** Small rounded photo/cover inside lists and grids, not a card. */
    val thumbnail: RoundedCornerShape = RoundedCornerShape(8.dp),
    /** Calm list row (settings/reorder rows), not a card. */
    val row: RoundedCornerShape = RoundedCornerShape(10.dp),
)

@Immutable
data class ThemeSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val screenHorizontal: Dp = 40.dp,
    val screenVertical: Dp = 28.dp,
    /** Left inset next to a nav rail; Bento tightens this to the design's 20 dp gap. */
    val contentStart: Dp = screenHorizontal,
    /** Right inset of the content area. */
    val contentEnd: Dp = screenHorizontal,
    val gridGap: Dp = 16.dp,
)

@Immutable
data class ThemeTokens(
    val colors: ThemeColors,
    val typography: ThemeTypography,
    val shapes: ThemeShapes,
    val spacing: ThemeSpacing,
    val focus: FocusStyle,
)
