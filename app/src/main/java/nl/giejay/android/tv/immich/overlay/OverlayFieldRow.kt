package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ReorderGrip
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.overlay.OverlayField

internal const val FIELD_ROW_HEIGHT_DP = 38
internal const val FIELD_ROW_PADDING_DP = 12
internal const val GRIP_ICON_DP = 13
private const val CALM_ALPHA = 0.10f

@Composable
internal fun ZoneFieldRow(
    field: OverlayField,
    isReordering: Boolean,
    isExpanded: Boolean,
    onClickRow: () -> Unit,
    onLongClickRow: () -> Unit,
    onCycleSize: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val spacing = ImmichTheme.spacing
    val colors = ImmichTheme.colors
    val background = if (isReordering) colors.accent.copy(alpha = CALM_ALPHA) else colors.surface

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(FIELD_ROW_HEIGHT_DP.dp)
                .tvSelectable(
                    shape = ImmichTheme.shapes.row,
                    selected = isReordering,
                    bordered = false,
                    onClick = onClickRow,
                    onLongClick = onLongClickRow,
                )
                .background(background)
                .padding(horizontal = FIELD_ROW_PADDING_DP.dp)
                .testTag("overlay_field_${field.type.name}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            ReorderGrip(isReordering = isReordering, gripSize = GRIP_ICON_DP.dp)
            Text(
                text = field.type.getTitle(context),
                style = ImmichTheme.typography.body,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            SizePill(label = stringResource(field.size.labelRes()))
        }
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = FIELD_ROW_PADDING_DP.dp, bottom = spacing.xxs)
                    .testTag("overlay_field_actions_${field.type.name}"),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                TvChip(
                    label = stringResource(R.string.overlay_field_size_label) +
                        " · " + stringResource(field.size.labelRes()),
                    selected = false,
                    onClick = onCycleSize,
                )
                TvChip(
                    label = stringResource(R.string.overlay_remove_field),
                    selected = false,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun SizePill(label: String) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Text(
        text = label,
        style = ImmichTheme.typography.caption,
        color = colors.muted,
        maxLines = 1,
        modifier = Modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.surfaceVariant)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
    )
}
