package nl.giejay.android.tv.immich.shared.util

import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val F_NUMBER_WHOLE_TOLERANCE = 0.05

// Cameras write zero or an empty text when they do not know a setting, so those count as missing.

internal fun formatAperture(fNumber: Double?): String? = fNumber?.takeIf { it > 0.0 }?.let { f ->
    val formatted = if (abs(f - f.roundToInt()) < F_NUMBER_WHOLE_TOLERANCE) {
        f.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.2f", f).trimEnd('0').trimEnd('.')
    }
    "ƒ/$formatted"
}

internal fun formatShutterSpeed(exposureTime: String?): String? =
    exposureTime?.trim()?.takeIf { it.isNotEmpty() }?.let { exposure ->
        if (exposure.endsWith("s", ignoreCase = true)) exposure else "$exposure s"
    }

internal fun formatIso(iso: Int?): String? = iso?.takeIf { it > 0 }?.let { "ISO $it" }

internal fun formatFocalLength(focalLength: Double?): String? =
    focalLength?.takeIf { it > 0.0 }?.let { "${it.roundToInt()} mm" }

/**
 * Exposure settings and focal length on one line, leaving out what the photo does not have.
 * Only spaces separate the settings, so a setting itself has none: `ƒ/2.8 1/250s ISO400 35mm`.
 */
internal fun formatCameraSettings(exif: AssetExifInfo?): String? = listOfNotNull(
    formatAperture(exif?.fNumber),
    formatShutterSpeed(exif?.exposureTime),
    formatIso(exif?.iso),
    formatFocalLength(exif?.focalLength),
).takeIf { it.isNotEmpty() }?.joinToString(" ") { it.replace(" ", "") }
