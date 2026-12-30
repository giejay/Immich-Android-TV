package nl.giejay.android.tv.immich.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.overlay.FieldSize
import nl.giejay.mediaslider.overlay.OverlayField
import nl.giejay.mediaslider.overlay.OverlayLayout
import nl.giejay.mediaslider.overlay.TextScale

private const val PREVIEW_SCALE_RATIO = 0.56f
private const val PREVIEW_MIN_SP = 8f
private const val PREVIEW_SHADOW_BLUR = 6f
private const val PREVIEW_SPACER_WIDTH_DP = 96
private const val PREVIEW_SPACER_RADIUS_DP = 3
private const val DASH_PX = 6f

/** Sample text or a spacer, at the size it has in the smaller preview of the TV screen. */
@Composable
internal fun PreviewZoneField(
    field: OverlayField,
    layout: OverlayLayout,
    textAlign: TextAlign,
) {
    if (field.isSpacer) {
        PreviewSpacer(field.size)
        return
    }
    val textStyle = ImmichTheme.typography.body.copy(
        fontSize = previewTextSize(field.size, layout.textScale),
        fontWeight = if (field.bold) FontWeight.Bold else FontWeight.Normal,
        shadow = if (layout.hasShadow(field)) {
            Shadow(color = Color.Black, blurRadius = PREVIEW_SHADOW_BLUR)
        } else {
            null
        },
    )
    Text(
        text = sampleTextFor(field.type),
        style = textStyle,
        color = Color(layout.textBrightness.applyTo(field.color.resolve(ImmichTheme.colors.onSurface.toArgb()))),
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A dashed box, because empty space alone would not show that there is a spacer. */
@Composable
private fun PreviewSpacer(size: FieldSize) {
    val color = ImmichTheme.colors.muted
    Box(
        modifier = Modifier
            .size(width = PREVIEW_SPACER_WIDTH_DP.dp, height = (size.spacerDp * PREVIEW_SCALE_RATIO).dp)
            .drawBehind {
                drawRoundRect(
                    color = color,
                    cornerRadius = CornerRadius(PREVIEW_SPACER_RADIUS_DP.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_PX, DASH_PX)),
                    ),
                )
            }
            .testTag("overlay_preview_spacer"),
    )
}

// Small text gets a minimum size, because it would be unreadable at the scale of the preview.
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
    MetaDataType.SPACER -> ""
}
