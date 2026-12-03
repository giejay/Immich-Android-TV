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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.focusMemory
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId

private const val SWATCH_SIZE_DP = 28
private const val HOME_MENU_WIDTH_DP = 250
private const val SECTION_ROW_HEIGHT_DP = 30
private const val ROW_GAP_DP = 2
private val AVAILABLE_THEMES = listOf(ThemeId.BENTO, ThemeId.CLASSIC)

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
private fun HomeMenuColumn(
    sections: List<HomeSectionSetting>,
    onAction: (AppearanceAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(stringResource(R.string.appearance_home_menu).uppercase())
            TvPillButton(
                label = stringResource(R.string.appearance_reset_home),
                onClick = { onAction(AppearanceAction.ResetHomeLayout) },
                modifier = Modifier.testTag("appearance_reset_home"),
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        ) {
            itemsIndexed(sections, key = { _, item -> item.section.name }) { index, item ->
                val canMove = item.section.canHide
                val nextCanHide = sections.getOrNull(index + 1)?.section?.canHide == true
                HomeMenuSectionRow(
                    item = item,
                    canMoveUp = canMove && index > 0,
                    canMoveDown = canMove && index < sections.lastIndex && nextCanHide,
                    onToggle = { onAction(AppearanceAction.ToggleSection(item.section)) },
                    onMoveUp = { onAction(AppearanceAction.MoveSectionUp(item.section)) },
                    onMoveDown = { onAction(AppearanceAction.MoveSectionDown(item.section)) },
                )
            }
        }
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.appearance_hidden_note),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
        )
    }
}

@Composable
private fun HomeMenuSectionRow(
    item: HomeSectionSetting,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val rowBg = if (item.visible) Color.Transparent else colors.surfaceRaised

    Row(
        modifier = Modifier
            .testTag("appearance_section_${item.section.name}")
            .fillMaxWidth()
            .height(SECTION_ROW_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.chip,
                selected = false,
                enabled = item.section.canHide,
                onClick = onToggle,
            )
            .background(rowBg)
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(item.section.titleRes),
            style = ImmichTheme.typography.body,
            color = if (item.visible) colors.onSurface else colors.muted,
            modifier = Modifier.weight(1f),
        )
        TvChip(label = "▲", selected = false, enabled = canMoveUp, onClick = onMoveUp)
        TvChip(label = "▼", selected = false, enabled = canMoveDown, onClick = onMoveDown)
        BentoSwitch(checked = item.visible)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = ImmichTheme.typography.caption,
        color = ImmichTheme.colors.muted,
    )
}
