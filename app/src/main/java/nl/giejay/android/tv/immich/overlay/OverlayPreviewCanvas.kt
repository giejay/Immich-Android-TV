package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.tvSelectable
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.OverlayVisibility
import nl.giejay.mediaslider.overlay.OverlayZone
import nl.giejay.mediaslider.overlay.Readability
import nl.giejay.mediaslider.overlay.TextScale

private const val PREVIEW_GRADIENT_TOP = 0xFF1E3A5F
private const val PREVIEW_GRADIENT_MID = 0xFF283A4E
private const val PREVIEW_GRADIENT_BOTTOM = 0xFF0E141C
private const val PREVIEW_TOP_SCRIM_ALPHA = 0.35f
private const val PREVIEW_SCRIM_ALPHA = 0.65f
private const val PREVIEW_SCALE_RATIO = 0.56f
private const val PREVIEW_MIN_SP = 8f
private const val PREVIEW_SHADOW_BLUR = 6f
private const val SELECTED_ZONE_TINT_ALPHA = 0.08f
private const val ZONE_MAX_WIDTH_DP = 190
private const val CENTER_ZONE_MAX_WIDTH_DP = 170

/**
 * Interactive 16:9 TV frame previewing all five [OverlayZone] slots with live selection.
 */
@Composable
fun OverlayPreviewCanvas(
    layout: OverlayLayout,
    selectedZone: OverlayZone,
    modifier: Modifier = Modifier,
    onSelectZone: (OverlayZone) -> Unit = {},
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Box(
        modifier = modifier
            .fillMaxWidth()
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
        Image(
            painter = painterResource(R.drawable.overlay_preview_sample),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        PreviewBackgroundScrim(layout)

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
                    onClick = { onSelectZone(zone) },
                    modifier = Modifier
                        .align(zoneAlignment(zone))
                        .padding(spacing.sm),
                )
            }
        }
    }
}

@Composable
private fun PreviewBackgroundScrim(layout: OverlayLayout) {
    if (layout.readability == Readability.SHADOW && layout.visibility != OverlayVisibility.NEVER) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = PREVIEW_TOP_SCRIM_ALPHA),
                            Color.Transparent,
                            Color.Black.copy(alpha = PREVIEW_SCRIM_ALPHA),
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun PreviewZoneBox(
    zone: OverlayZone,
    fields: List<OverlayField>,
    layout: OverlayLayout,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val textAlign = zoneTextAlign(zone)
    val maxWidth = if (zone == OverlayZone.BOTTOM_CENTER) CENTER_ZONE_MAX_WIDTH_DP.dp else ZONE_MAX_WIDTH_DP.dp
    val zoneBg = when {
        isSelected -> colors.accent.copy(alpha = SELECTED_ZONE_TINT_ALPHA)
        layout.readability == Readability.GLASS && fields.isNotEmpty() -> colors.scrim
        else -> colors.background.copy(alpha = 0.25f)
    }

    Column(
        modifier = modifier
            .testTag("overlay_zone_${zone.name}")
            .widthIn(min = 96.dp, max = maxWidth)
            .tvSelectable(
                shape = ImmichTheme.shapes.card,
                selected = isSelected,
                onClick = onClick,
            )
            .background(zoneBg)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        horizontalAlignment = zoneHorizontalAlign(zone),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        ZonePillTag(zone = zone, isSelected = isSelected)
        if (fields.isEmpty()) {
            Text(
                text = stringResource(R.string.overlay_empty_short),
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
private fun ZonePillTag(
    zone: OverlayZone,
    isSelected: Boolean,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    val bg = if (isSelected) colors.accent else colors.background
    val fg = if (isSelected) colors.onAccent else colors.muted
    val label = stringResource(zone.labelRes())
    val text = if (isSelected) {
        "$label ${stringResource(R.string.overlay_editing_suffix)}"
    } else {
        label
    }
    Text(
        text = text,
        style = ImmichTheme.typography.caption,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(ImmichTheme.shapes.pill)
            .background(bg)
            .padding(horizontal = spacing.xs, vertical = 2.dp),
    )
}

@Composable
private fun PreviewZoneField(
    field: OverlayField,
    layout: OverlayLayout,
    textAlign: TextAlign,
) {
    val textStyle = ImmichTheme.typography.body.copy(
        fontSize = previewTextSize(field.size, layout.textScale),
        fontWeight = if (field.bold) FontWeight.Bold else FontWeight.Normal,
        shadow = if (layout.readability == Readability.SHADOW) {
            Shadow(color = Color.Black, blurRadius = PREVIEW_SHADOW_BLUR)
        } else {
            null
        },
    )
    Text(
        text = sampleTextFor(field.type),
        style = textStyle,
        color = Color(layout.textBrightness.applyTo(ImmichTheme.colors.onSurface.toArgb())),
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

// One line per type; the compiler checks that a new type gets a sample too.
@Suppress("CyclomaticComplexMethod")
private fun sampleTextFor(type: MetaDataType): String = when (type) {
    MetaDataType.ALBUM_NAME -> "Summer in Italy"
    MetaDataType.CAMERA -> "Sony ILCE-7CM2"
    MetaDataType.CAMERA_SETTINGS -> "ƒ/2.8 1/250s ISO100 35mm"
    MetaDataType.LENS -> "FE 24-70mm F2.8 GM II"
    MetaDataType.FOCAL_LENGTH -> "35 mm"
    MetaDataType.APERTURE -> "ƒ/2.8"
    MetaDataType.SHUTTER_SPEED -> "1/250 s"
    MetaDataType.ISO -> "ISO 100"
    MetaDataType.CITY -> "Positano"
    MetaDataType.CLOCK -> "20:42"
    MetaDataType.COUNTRY -> "Italy"
    MetaDataType.DATE -> "Jul 4, 2026"
    MetaDataType.DATE_TIME -> "Jul 4, 2026, 18:30"
    MetaDataType.DESCRIPTION -> "Sunset over Positano"
    MetaDataType.FILENAME -> "IMG_0101.JPG"
    MetaDataType.FILEPATH -> "/2026/07/Italy"
    MetaDataType.MEDIA_COUNT -> "4 / 24"
    MetaDataType.PEOPLE -> "Alice, Bob"
    MetaDataType.TIME -> "18:30"
    MetaDataType.CURRENT_DATE -> "Dec 2, 2026"
}
