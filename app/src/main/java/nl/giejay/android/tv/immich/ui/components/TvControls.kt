package nl.giejay.android.tv.immich.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val CHIP_HEIGHT_DP = 26
private const val CHIP_HORIZONTAL_PADDING_DP = 12
private const val BUTTON_HEIGHT_DP = 32
private const val BUTTON_HORIZONTAL_PADDING_DP = 13
private const val CONTROL_ICON_DP = 13
private const val CONTROL_ICON_GAP_DP = 5
private const val SEGMENT_HEIGHT_DP = 23
private const val SEGMENT_TRACK_PADDING_DP = 2
private const val DISABLED_ALPHA = 0.4f

/** Full-pill filter chip matching the Bento design's `height: 52px; border-radius: 999px`. */
@Composable
fun TvChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
) {
    val colors = ImmichTheme.colors
    val bg = when {
        !enabled -> colors.surface
        selected -> colors.onSurface
        else -> colors.surface
    }
    val fg = when {
        !enabled -> colors.muted
        selected -> colors.background
        else -> colors.muted
    }
    Row(
        modifier = modifier
            .height(CHIP_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                selected = selected,
                enabled = enabled,
                bordered = false,
                focusBorderColor = colors.accent,
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = CHIP_HORIZONTAL_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CONTROL_ICON_GAP_DP.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                painter = painterResource(leadingIcon),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(CONTROL_ICON_DP.dp),
            )
        }
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Full-pill primary/secondary action button: 32 dp tall (the design's `height: 64px`), with an
 * optional vector icon. Icons are always real drawables, never inline Unicode glyphs, because a
 * fallback-font star/play glyph shifts the whole label's baseline.
 */
@Composable
fun TvPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
) {
    val colors = ImmichTheme.colors
    val bg = when {
        destructive -> colors.danger
        emphasized -> colors.accent
        else -> colors.onSurface.copy(alpha = SECONDARY_BUTTON_ALPHA)
    }
    val fg = when {
        destructive -> colors.onSurface
        emphasized -> colors.onAccent
        else -> colors.onSurface
    }
    val focusBorder = when {
        emphasized || destructive -> colors.onSurface
        else -> colors.accent
    }
    Row(
        modifier = modifier
            .height(BUTTON_HEIGHT_DP.dp)
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                selected = emphasized,
                enabled = enabled,
                bordered = false,
                focusBorderColor = focusBorder,
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = BUTTON_HORIZONTAL_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CONTROL_ICON_GAP_DP.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                painter = painterResource(leadingIcon),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(CONTROL_ICON_DP.dp),
            )
        }
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

private const val SECONDARY_BUTTON_ALPHA = 0.14f

/**
 * Segmented pill track (the Bento design's `.seg`): a calm `#15191F` track with a white active
 * segment. Used by the overlay editor's Layout for / Text size / Readability / Visibility groups.
 */
@Composable
fun <T> TvSegmentedControl(
    options: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionModifier: (T) -> Modifier = { Modifier },
) {
    val colors = ImmichTheme.colors
    Row(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.surface)
            .padding(SEGMENT_TRACK_PADDING_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(SEGMENT_TRACK_PADDING_DP.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = optionModifier(option)
                    .height(SEGMENT_HEIGHT_DP.dp)
                    .tvSelectable(
                        shape = ImmichTheme.shapes.pill,
                        selected = active,
                        bordered = false,
                        onClick = { onSelect(option) },
                    )
                    .background(if (active) colors.onSurface else Color.Transparent)
                    .padding(horizontal = CHIP_HORIZONTAL_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labelProvider(option),
                    style = ImmichTheme.typography.label,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) colors.background else colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun TvToggleRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvSelectable(
                shape = ImmichTheme.shapes.row,
                selected = checked,
                enabled = enabled,
                bordered = false,
                onClick = { onToggle(!checked) },
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = ImmichTheme.typography.body, color = colors.onSurface)
            if (!summary.isNullOrBlank()) {
                Text(text = summary, style = ImmichTheme.typography.caption, color = colors.muted)
            }
        }
        BentoSwitch(checked = checked)
    }
}

@Composable
fun TvLoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = ImmichTheme.colors.accent)
    }
}

@Composable
fun TvEmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.muted,
        )
    }
}

@Composable
fun TvErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = ImmichTheme.typography.body,
            color = ImmichTheme.colors.danger,
        )
        Spacer(modifier = Modifier.height(spacing.md))
        TvPillButton(
            label = stringResource(R.string.retry),
            emphasized = true,
            onClick = onRetry,
        )
    }
}

private const val SWITCH_WIDTH_DP = 32
private const val SWITCH_HEIGHT_DP = 18
private const val SWITCH_KNOB_DP = 12
private const val SWITCH_PAD_DP = 3

@Composable
fun BentoSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val trackColor = if (checked) colors.accent else colors.border
    val knobColor = if (checked) colors.onAccent else colors.muted
    Box(
        modifier = modifier
            .size(width = SWITCH_WIDTH_DP.dp, height = SWITCH_HEIGHT_DP.dp)
            .clip(CircleShape)
            .background(trackColor)
            .padding(SWITCH_PAD_DP.dp),
    ) {
        Box(
            modifier = Modifier
                .size(SWITCH_KNOB_DP.dp)
                .clip(CircleShape)
                .background(knobColor)
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart),
        )
    }
}
