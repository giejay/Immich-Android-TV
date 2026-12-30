package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvSegmentedControl
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayTextColor

private const val SWATCH_DP = 28
private const val SWATCH_RING_GAP_DP = 3
private const val SWATCH_GAP_DP = 3
private const val SWATCH_CHECK_DP = 12
private const val CHOSEN_RING_DP = 1.5f

/** Everything that can be changed about one [field]: its text style, or the height of a spacer. */
@Composable
internal fun OverlayFieldPanel(
    field: OverlayField,
    layout: OverlayLayout,
    onUpdate: (OverlayField) -> Unit,
    onRemove: () -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val shape = ImmichTheme.shapes.row
    Column(
        modifier = Modifier
            .padding(start = FIELD_ROW_PADDING_DP.dp, bottom = spacing.xxs)
            .fillMaxWidth()
            .background(ImmichTheme.colors.surfaceRaised, shape)
            .border(1.dp, ImmichTheme.colors.border, shape)
            .padding(horizontal = spacing.sm, vertical = spacing.xs)
            .testTag("overlay_field_actions_${field.key}"),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        val sizeLabel = if (field.isSpacer) R.string.overlay_spacer_height else R.string.overlay_field_size_label
        PanelRow(stringResource(sizeLabel)) {
            TvSegmentedControl(
                options = FieldSize.entries,
                selected = field.size,
                labelProvider = { stringResource(field.sizeLabelRes(it)) },
                onSelect = { onUpdate(field.copy(size = it)) },
                optionModifier = { size ->
                    Modifier.testTag("overlay_field_size_${size.name}").semantics { selected = size == field.size }
                },
            )
        }
        if (!field.isSpacer) {
            PanelRow(stringResource(R.string.overlay_field_color) + " · " + stringResource(field.color.labelRes())) {
                ColorSwatches(selected = field.color, onSelect = { onUpdate(field.copy(color = it)) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (!field.isSpacer) {
                ToggleChip(R.string.overlay_field_bold, "overlay_field_bold", field.bold) {
                    onUpdate(field.copy(bold = !field.bold))
                }
                ToggleChip(R.string.overlay_readability_shadow, "overlay_field_shadow", layout.hasShadow(field)) {
                    onUpdate(layout.toggleShadow(field))
                }
            }
            TvChip(
                label = stringResource(R.string.overlay_remove_field),
                selected = false,
                onClick = onRemove,
                modifier = Modifier.testTag("overlay_field_remove"),
            )
        }
    }
}

/** A label with its options on the right, or below it when they do not fit on one line. */
@Composable
private fun PanelRow(label: String, options: @Composable () -> Unit) {
    val spacing = ImmichTheme.spacing
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = ImmichTheme.typography.label,
            color = ImmichTheme.colors.muted,
            modifier = Modifier.padding(end = spacing.xs),
        )
        options()
    }
}

@Composable
private fun ToggleChip(labelRes: Int, tag: String, checked: Boolean, onClick: () -> Unit) {
    TvChip(
        label = stringResource(labelRes),
        selected = checked,
        onClick = onClick,
        modifier = Modifier.testTag(tag).semantics { selected = checked },
    )
}

@Composable
private fun ColorSwatches(selected: OverlayTextColor, onSelect: (OverlayTextColor) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(SWATCH_GAP_DP.dp)) {
        OverlayTextColor.entries.forEach { color ->
            ColorSwatch(color = color, isSelected = color == selected, onClick = { onSelect(color) })
        }
    }
}

@Composable
private fun ColorSwatch(color: OverlayTextColor, isSelected: Boolean, onClick: () -> Unit) {
    val label = stringResource(color.labelRes())
    val shape = ImmichTheme.shapes.pill
    // The rings for the focus and the chosen colour have a gap around the colour, to stand out on every one.
    Box(
        modifier = Modifier
            .testTag("overlay_field_color_${color.name}")
            .semantics {
                contentDescription = label
                this.selected = isSelected
            }
            .size(SWATCH_DP.dp)
            .tvSelectable(shape = shape, selected = isSelected, bordered = false, onClick = onClick)
            .border(CHOSEN_RING_DP.dp, if (isSelected) ImmichTheme.colors.onSurface else Color.Transparent, shape)
            .padding(SWATCH_RING_GAP_DP.dp)
            .background(color.onTheme(), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Icon(
                painter = painterResource(R.drawable.ic_bento_check),
                contentDescription = null,
                tint = ImmichTheme.colors.background,
                modifier = Modifier.size(SWATCH_CHECK_DP.dp),
            )
        }
    }
}

/** This colour, or the text colour of the theme for [OverlayTextColor.DEFAULT]. */
@Composable
internal fun OverlayTextColor.onTheme(): Color = Color(resolve(ImmichTheme.colors.onSurface.toArgb()))
