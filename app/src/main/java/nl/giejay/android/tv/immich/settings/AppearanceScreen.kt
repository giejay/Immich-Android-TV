package nl.giejay.android.tv.immich.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId

private const val SWATCH_SIZE_DP = 12
private val AVAILABLE_THEMES = listOf(ThemeId.BENTO, ThemeId.CLASSIC)

@Composable
fun AppearanceScreen(
    state: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    LazyColumn(
        modifier = modifier
            .testTag("appearance_screen")
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            horizontal = spacing.screenHorizontal,
            vertical = spacing.screenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "header") {
            AppearanceHeader()
        }
        item(key = "theme") {
            ThemeSelector(
                selectedTheme = state.themeId,
                onSelect = { onAction(AppearanceAction.SelectTheme(it)) },
            )
        }
        item(key = "accent") {
            AccentSelector(
                selectedAccent = state.accent,
                onSelect = { onAction(AppearanceAction.SelectAccent(it)) },
            )
        }
        item(key = "nav_position") {
            NavPositionSelector(
                selectedPosition = state.navPosition,
                onSelect = { onAction(AppearanceAction.SelectNavPosition(it)) },
            )
        }
        item(key = "sections_header") {
            SectionsHeaderRow(
                onReset = { onAction(AppearanceAction.ResetHomeLayout) },
            )
        }
        itemsIndexed(state.sections, key = { _, item -> item.section.name }) { index, item ->
            HomeSectionRow(
                item = item,
                canMoveUp = index > 0,
                canMoveDown = index < state.sections.lastIndex,
                onToggle = { onAction(AppearanceAction.ToggleSection(item.section)) },
                onMoveUp = { onAction(AppearanceAction.MoveSectionUp(item.section)) },
                onMoveDown = { onAction(AppearanceAction.MoveSectionDown(item.section)) },
            )
        }
    }
}

@Composable
private fun AppearanceHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xxs)) {
        Text(
            text = stringResource(R.string.appearance),
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
        Text(
            text = stringResource(R.string.appearance_desc),
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.muted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSelector(
    selectedTheme: ThemeId,
    onSelect: (ThemeId) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.appearance_theme),
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            AVAILABLE_THEMES.forEach { themeId ->
                TvChip(
                    label = stringResource(themeId.titleRes),
                    selected = selectedTheme == themeId,
                    onClick = { onSelect(themeId) },
                    modifier = Modifier.testTag("appearance_theme_${themeId.name}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentSelector(
    selectedAccent: AccentPreset,
    onSelect: (AccentPreset) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.appearance_accent),
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            AccentPreset.entries.forEach { preset ->
                AccentChip(
                    preset = preset,
                    selected = selectedAccent == preset,
                    onClick = { onSelect(preset) },
                )
            }
        }
    }
}

@Composable
private fun AccentChip(
    preset: AccentPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = if (selected) colors.accent else colors.surfaceVariant
    val fg = if (selected) colors.onAccent else colors.onSurface
    Row(
        modifier = Modifier
            .testTag("appearance_accent_${preset.name}")
            .tvSelectable(
                shape = ImmichTheme.shapes.chip,
                selected = selected,
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(SWATCH_SIZE_DP.dp)
                .clip(CircleShape)
                .border(
                    border = BorderStroke(1.dp, if (selected) colors.onAccent else colors.border),
                    shape = CircleShape,
                )
                .background(preset.accentColor),
        )
        Text(
            text = stringResource(preset.titleRes),
            style = ImmichTheme.typography.label,
            color = fg,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavPositionSelector(
    selectedPosition: NavPosition,
    onSelect: (NavPosition) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.appearance_nav_position),
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            NavPosition.entries.forEach { position ->
                TvChip(
                    label = stringResource(position.titleRes),
                    selected = selectedPosition == position,
                    onClick = { onSelect(position) },
                    modifier = Modifier.testTag("appearance_nav_${position.name}"),
                )
            }
        }
    }
}

@Composable
private fun SectionsHeaderRow(onReset: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.appearance_home_sections),
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.onBackground,
        )
        TvPillButton(
            label = stringResource(R.string.appearance_reset_home),
            onClick = onReset,
            modifier = Modifier.testTag("appearance_reset_home"),
        )
    }
}

@Composable
private fun HomeSectionRow(
    item: HomeSectionSetting,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val statusLabel = when {
        !item.section.canHide -> stringResource(R.string.section_pinned)
        item.visible -> stringResource(R.string.section_visible)
        else -> stringResource(R.string.section_hidden)
    }
    Row(
        modifier = Modifier
            .testTag("appearance_section_${item.section.name}")
            .fillMaxWidth()
            .clip(ImmichTheme.shapes.card)
            .background(colors.surface)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(item.section.titleRes),
            style = ImmichTheme.typography.body,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        TvChip(
            label = statusLabel,
            selected = item.visible,
            enabled = item.section.canHide,
            onClick = onToggle,
        )
        TvChip(
            label = stringResource(R.string.move_up),
            selected = false,
            enabled = canMoveUp,
            onClick = onMoveUp,
        )
        TvChip(
            label = stringResource(R.string.move_down),
            selected = false,
            enabled = canMoveDown,
            onClick = onMoveDown,
        )
    }
    Spacer(modifier = Modifier.height(spacing.xxs))
}
