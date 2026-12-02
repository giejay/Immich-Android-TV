package nl.giejay.android.tv.immich.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

@Composable
fun TvChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = when {
        !enabled -> colors.surface
        selected -> colors.accent
        else -> colors.surfaceVariant
    }
    val fg = when {
        !enabled -> colors.muted
        selected -> colors.onAccent
        else -> colors.onSurface
    }
    Box(
        modifier = modifier
            .tvSelectable(
                shape = ImmichTheme.shapes.chip,
                selected = selected,
                enabled = enabled,
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun TvPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = when {
        destructive -> colors.danger
        emphasized -> colors.accent
        else -> colors.surfaceVariant
    }
    val fg = when {
        destructive -> colors.onSurface
        emphasized -> colors.onAccent
        else -> colors.onSurface
    }
    Box(
        modifier = modifier
            .tvSelectable(
                shape = ImmichTheme.shapes.pill,
                selected = emphasized,
                enabled = enabled,
                onClick = onClick,
            )
            .background(bg)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun TvToggleRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvSelectable(
                shape = ImmichTheme.shapes.card,
                selected = checked,
                onClick = { onToggle(!checked) },
            )
            .background(colors.surface)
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
        val pillBg = if (checked) colors.accent else colors.surfaceVariant
        val pillFg = if (checked) colors.onAccent else colors.muted
        Text(
            text = if (checked) "ON" else "OFF",
            style = ImmichTheme.typography.caption,
            color = pillFg,
            modifier = Modifier
                .background(pillBg, ImmichTheme.shapes.pill)
                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
        )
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
