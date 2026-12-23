package nl.giejay.android.tv.immich.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.home.HomeSectionSetting
import nl.giejay.android.tv.immich.ui.components.BentoSwitch
import nl.giejay.android.tv.immich.ui.components.ReorderGrip
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.handleVerticalReorderKey
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val SECTION_ROW_HEIGHT_DP = 30
private const val ROW_GAP_DP = 2
private const val REORDER_BG_ALPHA = 0.10f
private const val HOME_MENU_GRIP_DP = 11

@Composable
internal fun HomeMenuColumn(
    sections: List<HomeSectionSetting>,
    onAction: (AppearanceAction) -> Unit,
    modifier: Modifier = Modifier,
    showHomeOverview: Boolean = true,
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
                .onFocusChanged { if (!it.hasFocus) reordering = null }
                .onKeyEvent { event ->
                    handleVerticalReorderKey(
                        reordering = reordering,
                        event = event,
                        onMoveUp = { onAction(AppearanceAction.MoveSectionUp(it)) },
                        onMoveDown = { onAction(AppearanceAction.MoveSectionDown(it)) },
                    )
                },
            verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        ) {
            item(key = HOME_OVERVIEW_ID) {
                HomeOverviewToggleRow(
                    visible = showHomeOverview,
                    onClick = {
                        reordering = null
                        onAction(AppearanceAction.ToggleHomeOverview)
                    },
                )
            }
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

/**
 * Top toggle for the Home overview screen itself; sits above the reorderable section rows and
 * aligns with them using an empty grip spacer since Home is not reorderable.
 */
@Composable
private fun HomeOverviewToggleRow(
    visible: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val label = stringResource(R.string.home_overview) +
        if (visible) "" else stringResource(R.string.appearance_hidden_suffix)

    Row(
        modifier = Modifier
            .testTag("appearance_section_$HOME_OVERVIEW_ID")
            .fillMaxWidth()
            .height(SECTION_ROW_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                selected = false,
                bordered = false,
                enabled = true,
                onClick = onClick,
            )
            .background(if (visible) Color.Transparent else colors.surfaceRaised)
            .padding(horizontal = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Spacer(modifier = Modifier.size(HOME_MENU_GRIP_DP.dp))
        Text(
            text = label,
            style = ImmichTheme.typography.body,
            color = if (visible) colors.onSurface else colors.muted,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        BentoSwitch(checked = visible)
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
        isReordering -> colors.accent.copy(alpha = REORDER_BG_ALPHA)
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
        ReorderGrip(isReordering = isReordering, gripSize = HOME_MENU_GRIP_DP.dp)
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
