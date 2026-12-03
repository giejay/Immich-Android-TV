package nl.giejay.android.tv.immich.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId

private const val THEME_CARD_WIDTH_DP = 116
private const val THEME_CARD_HEIGHT_DP = 66
private const val NAV_CARD_WIDTH_DP = 116
private const val NAV_CARD_HEIGHT_DP = 54
private const val MINI_RADIUS_DP = 8
private const val MINI_INNER_RADIUS_DP = 3
private const val MINI_RAIL_WIDTH_DP = 8
private const val MINI_TOP_BAR_HEIGHT_DP = 7
private const val MINI_TOP_BAR_FRACTION = 0.45f
private const val MINI_BOTTOM_TILES = 3
private const val CLASSIC_SIDEBAR_ROWS = 4
private const val CLASSIC_GRID_COLS = 3
private const val CLASSIC_CARD_BG = 0xFF1A1E26
private const val CLASSIC_ACCENT_BAR = 0xFF4F6680

@Composable
internal fun ThemePreviewCard(
    themeId: ThemeId,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val label = stringResource(themeId.titleRes)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Box(
            modifier = modifier
                .testTag("appearance_theme_${themeId.name}")
                .size(width = THEME_CARD_WIDTH_DP.dp, height = THEME_CARD_HEIGHT_DP.dp)
                .tvSelectable(
                    shape = RoundedCornerShape(MINI_RADIUS_DP.dp),
                    selected = selected,
                    onClick = onClick,
                ),
        ) {
            if (themeId == ThemeId.BENTO) BentoMiniaturePreview() else ClassicMiniaturePreview()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = label,
                style = ImmichTheme.typography.label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) colors.onSurface else colors.muted,
            )
            if (selected) {
                Text(
                    text = stringResource(R.string.appearance_theme_current),
                    style = ImmichTheme.typography.label,
                    color = colors.muted,
                )
            }
        }
    }
}

@Composable
private fun BentoMiniaturePreview() {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MiniBlock(
            color = colors.surfaceRaised,
            modifier = Modifier
                .width(MINI_RAIL_WIDTH_DP.dp)
                .fillMaxHeight(),
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            BentoMiniTopCluster(modifier = Modifier.weight(2f).fillMaxWidth())
            BentoMiniBottomRow(modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun BentoMiniTopCluster(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        MiniBlock(color = colors.surfaceVariant, modifier = Modifier.weight(1f).fillMaxHeight())
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                MiniBlock(color = colors.surfaceRaised, modifier = Modifier.weight(1f).fillMaxHeight())
                MiniBlock(color = colors.surfaceRaised, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            MiniBlock(color = colors.border, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun BentoMiniBottomRow(modifier: Modifier = Modifier) {
    val colors = ImmichTheme.colors
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(MINI_BOTTOM_TILES) {
            MiniBlock(color = colors.surfaceRaised, modifier = Modifier.weight(1f).fillMaxHeight())
        }
        MiniBlock(color = colors.accent, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun ClassicMiniaturePreview() {
    val colors = ImmichTheme.colors
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(CLASSIC_CARD_BG))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Column(
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight()
                .background(colors.surface, RoundedCornerShape(MINI_INNER_RADIUS_DP.dp))
                .padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(CLASSIC_SIDEBAR_ROWS) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(if (index == 0) Color(CLASSIC_ACCENT_BAR) else colors.border, CircleShape),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(2) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(CLASSIC_GRID_COLS) {
                        MiniBlock(color = colors.surfaceVariant, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavPreviewCard(
    position: NavPosition,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val barColor = if (selected) colors.accent else colors.muted
    val labelRes = when (position) {
        NavPosition.LEFT -> R.string.appearance_nav_left_rail
        NavPosition.TOP -> R.string.appearance_nav_top_bar
        NavPosition.RIGHT -> R.string.appearance_nav_right_rail
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Box(
            modifier = Modifier
                .testTag("appearance_nav_${position.name}")
                .size(width = NAV_CARD_WIDTH_DP.dp, height = NAV_CARD_HEIGHT_DP.dp)
                .tvSelectable(
                    shape = RoundedCornerShape(MINI_RADIUS_DP.dp),
                    selected = selected,
                    onClick = onClick,
                )
                .background(colors.surface)
                .padding(5.dp),
        ) {
            NavPreviewFrame(position = position, barColor = barColor)
        }
        Text(
            text = stringResource(labelRes),
            style = ImmichTheme.typography.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onSurface else colors.muted,
        )
    }
}

@Composable
private fun NavPreviewFrame(position: NavPosition, barColor: Color) {
    val contentColor = ImmichTheme.colors.surfaceVariant
    when (position) {
        NavPosition.LEFT -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            MiniBlock(color = barColor, modifier = Modifier.width(MINI_RAIL_WIDTH_DP.dp).fillMaxHeight())
            MiniBlock(color = contentColor, modifier = Modifier.weight(1f).fillMaxHeight())
        }
        NavPosition.RIGHT -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            MiniBlock(color = contentColor, modifier = Modifier.weight(1f).fillMaxHeight())
            MiniBlock(color = barColor, modifier = Modifier.width(MINI_RAIL_WIDTH_DP.dp).fillMaxHeight())
        }
        NavPosition.TOP -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(MINI_TOP_BAR_FRACTION)
                    .height(MINI_TOP_BAR_HEIGHT_DP.dp)
                    .clip(CircleShape)
                    .background(barColor),
            )
            MiniBlock(color = contentColor, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun MiniBlock(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(MINI_INNER_RADIUS_DP.dp))
            .background(color),
    )
}
