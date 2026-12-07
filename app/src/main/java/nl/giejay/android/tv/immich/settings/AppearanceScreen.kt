package nl.giejay.android.tv.immich.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.focusMemory
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId

private const val SWATCH_SIZE_DP = 28
private const val HOME_MENU_WIDTH_DP = 250
private const val SECTION_ROW_HEIGHT_DP = 30
private const val ROW_GAP_DP = 2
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
    var reordering by remember { mutableStateOf<HomeSection?>(null) }
    BackHandler(enabled = reordering != null) { reordering = null }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        HomeMenuHeader(isReordering = reordering != null)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .onKeyEvent { event -> handleSectionReorderKey(reordering, onAction, event) },
            verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        ) {
            itemsIndexed(sections, key = { _, item -> item.section.name }) { _, item ->
                HomeMenuSectionRow(
                    item = item,
                    isReordering = reordering == item.section,
                    onClickRow = {
                        if (reordering != null) {
                            reordering = null
                        } else if (item.section.canHide) {
                            onAction(AppearanceAction.ToggleSection(item.section))
                        }
                    },
                    onLongClickRow = {
                        reordering = if (reordering == item.section) null else item.section
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(spacing.xs))
        HomeMenuFooter(onAction = onAction)
    }
}

/** `HOME & MENU` plus the calm reorder hint, which turns accent while a row is being moved. */
@Composable
private fun HomeMenuHeader(isReordering: Boolean) {
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel(stringResource(R.string.appearance_home_menu).uppercase())
        Text(
            text = if (isReordering) {
                stringResource(R.string.overlay_reorder_hint)
            } else {
                stringResource(R.string.appearance_reorder_hint_long_press)
            },
            style = ImmichTheme.typography.caption,
            color = if (isReordering) ImmichTheme.colors.accent else ImmichTheme.colors.muted,
        )
    }
}

@Composable
private fun HomeMenuFooter(onAction: (AppearanceAction) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.appearance_hidden_note),
            style = ImmichTheme.typography.caption,
            color = ImmichTheme.colors.muted,
            modifier = Modifier.weight(1f),
        )
        TvChip(
            label = stringResource(R.string.appearance_reset_home),
            selected = false,
            onClick = { onAction(AppearanceAction.ResetHomeLayout) },
            modifier = Modifier.testTag("appearance_reset_home"),
        )
    }
}

/** D-pad Up/Down move the section in reorder mode; everything else falls through. */
private fun handleSectionReorderKey(
    reordering: HomeSection?,
    onAction: (AppearanceAction) -> Unit,
    event: KeyEvent,
): Boolean {
    val target = reordering
    if (target == null || event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionUp -> {
            onAction(AppearanceAction.MoveSectionUp(target))
            true
        }
        Key.DirectionDown -> {
            onAction(AppearanceAction.MoveSectionDown(target))
            true
        }
        else -> false
    }
}

/**
 * A calm home-menu row: a grip, the section name (with a muted `· hidden` suffix) and a switch.
 * Short OK toggles visibility; long-press OK enters reorder mode where D-pad Up/Down moves it.
 */
@Composable
private fun HomeMenuSectionRow(
    item: HomeSectionSetting,
    isReordering: Boolean,
    onClickRow: () -> Unit,
    onLongClickRow: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val rowBg = when {
        isReordering -> colors.accent.copy(alpha = 0.10f)
        item.visible -> Color.Transparent
        else -> colors.surfaceRaised
    }
    val label = stringResource(item.section.titleRes) +
        if (item.visible) "" else stringResource(R.string.appearance_hidden_suffix)

    Row(
        modifier = Modifier
            .testTag("appearance_section_${item.section.name}")
            .fillMaxWidth()
            .height(SECTION_ROW_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                selected = isReordering,
                bordered = false,
                enabled = item.section.canHide,
                onLongClick = if (item.section.canHide) onLongClickRow else null,
                onClick = onClickRow,
            )
            .background(rowBg)
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        ReorderGrip(isReordering = isReordering)
        Text(
            text = label,
            style = ImmichTheme.typography.body,
            color = if (item.visible) colors.onSurface else colors.muted,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        BentoSwitch(checked = item.visible)
    }
}

@Composable
private fun ReorderGrip(isReordering: Boolean) {
    val colors = ImmichTheme.colors
    if (!isReordering) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_grip),
            contentDescription = stringResource(R.string.overlay_reorder_hint),
            tint = colors.muted,
            modifier = Modifier.size(11.dp),
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_caret_up),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(9.dp),
        )
        Icon(
            painter = painterResource(R.drawable.ic_bento_caret_down),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(9.dp),
        )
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
