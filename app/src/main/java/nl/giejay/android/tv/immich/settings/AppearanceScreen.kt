package nl.giejay.android.tv.immich.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.focusMemory
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId

private const val SWATCH_SIZE_DP = 28
private const val HOME_MENU_WIDTH_DP = 240
private val AVAILABLE_THEMES = listOf(ThemeId.BENTO)

@Composable
fun AppearanceScreen(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Entering from the category list starts at the selected theme, then remembers the last item.
    val entryRequester = remember { FocusRequester() }
    Row(
        modifier = modifier
            .testTag("appearance_screen")
            .fillMaxSize()
            .focusMemory(entryRequester),
        horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.lg),
    ) {
        AppearanceMiddleColumn(
            state = state,
            onAction = onAction,
            entryRequester = entryRequester,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        HomeMenuColumn(
            sections = state.sections,
            showHomeOverview = state.showHomeOverview,
            onAction = onAction,
            modifier = Modifier
                .width(HOME_MENU_WIDTH_DP.dp)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun AppearanceMiddleColumn(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    entryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            SectionLabel(stringResource(R.string.appearance_theme).uppercase())
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                AVAILABLE_THEMES.forEach { themeId ->
                    val selected = state.themeId == themeId
                    ThemePreviewCard(
                        themeId = themeId,
                        selected = selected,
                        onClick = { onAction(AppearanceAction.SelectTheme(themeId)) },
                        modifier = if (selected) Modifier.focusRequester(entryRequester) else Modifier,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            SectionLabel(stringResource(R.string.appearance_nav_position).uppercase())
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                NavPosition.entries.forEach { position ->
                    NavPreviewCard(
                        position = position,
                        selected = state.navPosition == position,
                        onClick = { onAction(AppearanceAction.SelectNavPosition(position)) },
                    )
                }
            }
        }
        AccentSwatchSelector(
            selectedAccent = state.accent,
            onSelect = { onAction(AppearanceAction.SelectAccent(it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentSwatchSelector(
    selectedAccent: AccentPreset,
    onSelect: (AccentPreset) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SectionLabel(stringResource(R.string.appearance_accent).uppercase())
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                AccentPreset.entries.forEach { preset ->
                    AccentSwatch(
                        preset = preset,
                        selected = selectedAccent == preset,
                        onClick = { onSelect(preset) },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.appearance_accent_hint),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
    }
}

@Composable
private fun AccentSwatch(
    preset: AccentPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val ringBorder = if (selected) BorderStroke(2.dp, colors.onSurface) else null
    Box(
        modifier = Modifier
            .testTag("appearance_accent_${preset.name}")
            .size(SWATCH_SIZE_DP.dp)
            .clip(CircleShape)
            .then(if (ringBorder != null) Modifier.border(ringBorder, CircleShape) else Modifier)
            .padding(if (selected) 3.dp else 0.dp)
            .tvSelectable(
                shape = CircleShape,
                selected = selected,
                onClick = onClick,
            )
            .background(preset.accentColor, CircleShape),
    )
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        style = ImmichTheme.typography.caption,
        color = ImmichTheme.colors.muted,
    )
}
