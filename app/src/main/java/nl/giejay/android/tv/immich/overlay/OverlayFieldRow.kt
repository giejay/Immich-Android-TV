package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.ui.components.ReorderGrip
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayTextColor

internal const val FIELD_ROW_HEIGHT_DP = 38
internal const val FIELD_ROW_PADDING_DP = 12
internal const val GRIP_ICON_DP = 13
private const val COLOR_DOT_DP = 10
private const val CALM_ALPHA = 0.10f

@Composable
internal fun ZoneFieldRow(
    field: OverlayField,
    layout: OverlayLayout,
    isReordering: Boolean,
    isExpanded: Boolean,
    onClickRow: () -> Unit,
    onLongClickRow: () -> Unit,
    onUpdate: (OverlayField) -> Unit,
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
                .testTag("overlay_field_${field.key}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            ReorderGrip(isReordering = isReordering, gripSize = GRIP_ICON_DP.dp)
            Text(
                text = field.type.getTitle(context),
                style = ImmichTheme.typography.body,
                color = if (field.isSpacer) colors.muted else colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (field.color != OverlayTextColor.DEFAULT) {
                Box(
                    modifier = Modifier
                        .size(COLOR_DOT_DP.dp)
                        .background(field.color.onTheme(), ImmichTheme.shapes.pill),
                )
            }
            SizePill(label = stringResource(field.sizeLabelRes()))
        }
        if (isExpanded) {
            OverlayFieldPanel(field = field, layout = layout, onUpdate = onUpdate, onRemove = onRemove)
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
