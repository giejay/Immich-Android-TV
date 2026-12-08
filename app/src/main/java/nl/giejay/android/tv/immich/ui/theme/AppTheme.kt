package nl.giejay.android.tv.immich.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import nl.giejay.mediaslider.overlay.SliderStyle

@Immutable
data class MediaCardModel(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val badge: String? = null,
    val selected: Boolean = false,
    val isVideo: Boolean = false,
    val isFavorite: Boolean = false,
)

@Immutable
data class PersonModel(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
    val selected: Boolean = false,
    /** Small status pill on the card, e.g. the hidden badge. Ignored while [selected]. */
    val badge: String? = null,
    /** Number of photos the person appears in, when the server can report it. */
    val photoCount: Int? = null,
)

@Immutable
data class NavDestination(
    val id: String,
    @StringRes val titleRes: Int,
    val badge: String? = null,
)

@Immutable
data class HomeSectionState(
    val sectionId: String,
    @StringRes val titleRes: Int,
    /** Concrete title overriding [titleRes] (e.g. Seasonal's "December past"). */
    @StringRes val titleFormatRes: Int? = null,
    val titleArgs: List<String> = emptyList(),
    val subtitle: String? = null,
    /** Localised, formatted alternative to [subtitle], resolved where the text is shown. */
    @StringRes val subtitleRes: Int? = null,
    val subtitleArgs: List<String> = emptyList(),
    val cards: List<MediaCardModel> = emptyList(),
    val people: List<PersonModel> = emptyList(),
    /** Optional backdrop thumbnail url for bottom bento tiles. */
    val backdropUrl: String? = null,
    /** Small accent badge, e.g. Recent's "+12 this week". */
    val badgeCount: Int? = null,
    /** Shared albums, shown as "<N> shared with you" on the Albums tile. */
    val sharedCount: Int = 0,
    /** Whether the screen saver tile's switch is on. */
    val enabled: Boolean = true,
)

sealed interface HomeAction {
    data class OpenSection(val sectionId: String) : HomeAction
    data class OpenCard(val sectionId: String, val card: MediaCardModel) : HomeAction
    data class OpenPerson(val person: PersonModel) : HomeAction
    data object OpenScreensaverSettings : HomeAction
    data object ToggleScreensaver : HomeAction
}

interface ThemeComponents {
    @Composable
    fun MediaCard(
        model: MediaCardModel,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        onFocus: () -> Unit = {},
    )

    @Composable
    fun PersonAvatar(
        model: PersonModel,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        onFocus: () -> Unit = {},
    )

    @Composable
    fun NavItem(
        item: NavDestination,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    )
}

fun interface HomeRenderer {
    @Composable
    fun Render(
        sections: List<HomeSectionState>,
        onAction: (HomeAction) -> Unit,
        modifier: Modifier,
    )
}

@Immutable
data class AppTheme(
    val id: ThemeId,
    val tokens: ThemeTokens,
    val components: ThemeComponents,
    val home: HomeRenderer,
) {
    fun toSliderStyle(): SliderStyle = SliderStyle(
        primaryTextColor = tokens.colors.onSurface.toArgb(),
        secondaryTextColor = tokens.colors.muted.toArgb(),
        accentColor = tokens.colors.accent.toArgb(),
        onAccentColor = tokens.colors.onAccent.toArgb(),
        surfaceColor = tokens.colors.scrim.toArgb(),
        borderColor = tokens.colors.border.toArgb(),
    )
}

val LocalAppTheme = staticCompositionLocalOf<AppTheme> {
    error("No AppTheme provided via ImmichTvTheme")
}

object ImmichTheme {
    val current: AppTheme
        @Composable
        @ReadOnlyComposable
        get() = LocalAppTheme.current

    val tokens: ThemeTokens
        @Composable
        @ReadOnlyComposable
        get() = current.tokens

    val colors: ThemeColors
        @Composable
        @ReadOnlyComposable
        get() = current.tokens.colors

    val typography: ThemeTypography
        @Composable
        @ReadOnlyComposable
        get() = current.tokens.typography

    val shapes: ThemeShapes
        @Composable
        @ReadOnlyComposable
        get() = current.tokens.shapes

    val spacing: ThemeSpacing
        @Composable
        @ReadOnlyComposable
        get() = current.tokens.spacing

    val components: ThemeComponents
        @Composable
        @ReadOnlyComposable
        get() = current.components
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ImmichTvTheme(
    theme: AppTheme,
    content: @Composable () -> Unit,
) {
    val materialScheme: ColorScheme = darkColorScheme(
        primary = theme.tokens.colors.accent,
        onPrimary = theme.tokens.colors.onAccent,
        background = theme.tokens.colors.background,
        onBackground = theme.tokens.colors.onBackground,
        surface = theme.tokens.colors.surface,
        onSurface = theme.tokens.colors.onSurface,
        surfaceVariant = theme.tokens.colors.surfaceVariant,
        outline = theme.tokens.colors.border,
        error = theme.tokens.colors.danger,
    )
    CompositionLocalProvider(LocalAppTheme provides theme) {
        MaterialTheme(
            colorScheme = materialScheme,
        ) {
            Box(modifier = Modifier.semantics { testTagsAsResourceId = true }) {
                content()
            }
        }
    }
}
