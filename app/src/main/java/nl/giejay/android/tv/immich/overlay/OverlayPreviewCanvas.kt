package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextScale

private const val PREVIEW_ASPECT_RATIO = 16f / 9f
private const val PREVIEW_GRADIENT_TOP = 0xFF1E3A5F
private const val PREVIEW_GRADIENT_MID = 0xFF334155
private const val PREVIEW_GRADIENT_BOTTOM = 0xFF0F172A
private const val PREVIEW_SCRIM_ALPHA = 0.72f
private const val PREVIEW_SCALE_RATIO = 0.56f
private const val PREVIEW_MIN_SP = 8f
private const val PREVIEW_SHADOW_BLUR = 6f
private const val SELECTED_ZONE_BORDER_DP = 1.5f
private const val UNSELECTED_ZONE_BORDER_ALPHA = 0.25f

/**
 * Live 16:9 TV frame previewing all five [OverlayZone] slots with sample metadata values.
 */
@Composable
fun OverlayPreviewCanvas(
    layout: OverlayLayout,
    selectedZone: OverlayZone,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_ASPECT_RATIO)
            .clip(ImmichTheme.shapes.tile)
            .border(1.dp, colors.border, ImmichTheme.shapes.tile)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(PREVIEW_GRADIENT_TOP),
                        Color(PREVIEW_GRADIENT_MID),
                        Color(PREVIEW_GRADIENT_BOTTOM),
                    ),
                ),
            ),
    ) {
        if (layout.readability == Readability.SHADOW && layout.hasBottomFields &&
            layout.visibility != OverlayVisibility.NEVER
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = PREVIEW_SCRIM_ALPHA),
                            ),
                        ),
                    ),
            )
        }

        if (layout.visibility == OverlayVisibility.NEVER) {
            Text(
                text = stringResource(R.string.overlay_visibility_never),
                style = ImmichTheme.typography.label,
                color = colors.muted,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(colors.scrim, ImmichTheme.shapes.pill)
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
            )
        } else {
            OverlayZone.entries.forEach { zone ->
                PreviewZoneBox(
                    zone = zone,
                    fields = layout.fieldsIn(zone),
                    layout = layout,
                    isSelected = zone == selectedZone,
                    modifier = Modifier
                        .align(zoneAlignment(zone))
                        .padding(spacing.sm),
                )
            }
        }
    }
}

@Composable
private fun PreviewZoneBox(
    zone: OverlayZone,
    fields: List<OverlayField>,
    layout: OverlayLayout,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val textAlign = zoneTextAlign(zone)
    val glassBg = if (layout.readability == Readability.GLASS && fields.isNotEmpty()) {
        Modifier.background(colors.scrim, ImmichTheme.shapes.chip)
    } else {
        Modifier
    }
    val borderColor = if (isSelected) {
        colors.accent
    } else {
        colors.border.copy(alpha = UNSELECTED_ZONE_BORDER_ALPHA)
    }

    Column(
        modifier = modifier
            .clip(ImmichTheme.shapes.chip)
            .then(glassBg)
            .border(
                border = BorderStroke(if (isSelected) SELECTED_ZONE_BORDER_DP.dp else 1.dp, borderColor),
                shape = ImmichTheme.shapes.chip,
            )
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        horizontalAlignment = zoneHorizontalAlign(zone),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        if (fields.isEmpty()) {
            Text(
                text = stringResource(zone.labelRes()),
                style = ImmichTheme.typography.caption,
                color = if (isSelected) colors.accent else colors.muted,
                textAlign = textAlign,
            )
        } else {
            fields.forEach { field ->
                PreviewZoneField(field = field, layout = layout, textAlign = textAlign)
            }
        }
    }
}

@Composable
private fun PreviewZoneField(
    field: OverlayField,
    layout: OverlayLayout,
    textAlign: TextAlign,
) {
    val textStyle = ImmichTheme.typography.body.copy(
        fontSize = previewTextSize(field.size, layout.textScale),
        fontWeight = FontWeight.Bold,
        shadow = if (layout.readability == Readability.SHADOW) {
            Shadow(color = Color.Black, blurRadius = PREVIEW_SHADOW_BLUR)
        } else {
            null
        },
    )
    Text(
        text = sampleTextFor(field.type),
        style = textStyle,
        color = ImmichTheme.colors.onSurface,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun zoneHorizontalAlign(zone: OverlayZone): Alignment.Horizontal = when (zone) {
    OverlayZone.TOP_LEFT, OverlayZone.BOTTOM_LEFT -> Alignment.Start
    OverlayZone.BOTTOM_CENTER -> Alignment.CenterHorizontally
    OverlayZone.TOP_RIGHT, OverlayZone.BOTTOM_RIGHT -> Alignment.End
}

private fun zoneTextAlign(zone: OverlayZone): TextAlign = when (zone) {
    OverlayZone.TOP_LEFT, OverlayZone.BOTTOM_LEFT -> TextAlign.Start
    OverlayZone.BOTTOM_CENTER -> TextAlign.Center
    OverlayZone.TOP_RIGHT, OverlayZone.BOTTOM_RIGHT -> TextAlign.End
}

private fun zoneAlignment(zone: OverlayZone): Alignment = when (zone) {
    OverlayZone.TOP_LEFT -> Alignment.TopStart
    OverlayZone.TOP_RIGHT -> Alignment.TopEnd
    OverlayZone.BOTTOM_LEFT -> Alignment.BottomStart
    OverlayZone.BOTTOM_CENTER -> Alignment.BottomCenter
    OverlayZone.BOTTOM_RIGHT -> Alignment.BottomEnd
}

private fun previewTextSize(size: FieldSize, textScale: TextScale): TextUnit =
    (size.sp * textScale.factor * PREVIEW_SCALE_RATIO).coerceAtLeast(PREVIEW_MIN_SP).sp

private fun sampleTextFor(type: MetaDataType): String = when (type) {
    MetaDataType.ALBUM_NAME -> "Summer in Italy"
    MetaDataType.CAMERA -> "Sony ILCE-7CM2"
    MetaDataType.CITY -> "Positano"
    MetaDataType.CLOCK -> "20:42"
    MetaDataType.COUNTRY -> "Italy"
    MetaDataType.DATE -> "Jul 4, 2026"
    MetaDataType.DESCRIPTION -> "Sunset over Positano"
    MetaDataType.FILENAME -> "IMG_0101.JPG"
    MetaDataType.FILEPATH -> "/2026/07/Italy"
    MetaDataType.MEDIA_COUNT -> "4 / 24"
    MetaDataType.PEOPLE -> "Alice, Bob"
    MetaDataType.TIME -> "18:30"
    MetaDataType.CURRENT_DATE -> "Dec 2, 2026"
}
