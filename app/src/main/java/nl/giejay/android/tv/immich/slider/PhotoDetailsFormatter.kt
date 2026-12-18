package nl.giejay.android.tv.immich.slider

import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val F_NUMBER_WHOLE_TOLERANCE = 0.05
private val DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", Locale.getDefault())
private val INTERNAL_UPLOAD_PREFIXES = listOf(
    "/usr/src/app/upload/library/",
    "/usr/src/app/upload/upload/",
    "upload/library/",
    "upload/upload/",
)

/** Formats Immich EXIF, dates, coordinates, and folder paths cleanly for [PhotoDetailsSheet]. */
internal object PhotoDetailsFormatter {

    fun formatLocation(city: String?, state: String?, country: String?): String? =
        listOfNotNull(
            city?.trim()?.takeIf { it.isNotEmpty() },
            state?.trim()?.takeIf { it.isNotEmpty() },
            country?.trim()?.takeIf { it.isNotEmpty() },
        ).distinct().takeIf { it.isNotEmpty() }?.joinToString(", ")

    fun formatCoordinates(latitude: Double?, longitude: Double?): String? {
        if (latitude == null || longitude == null) return null
        val latDir = if (latitude >= 0) "N" else "S"
        val lonDir = if (longitude >= 0) "E" else "W"
        return String.format(Locale.US, "%.4f° %s, %.4f° %s", abs(latitude), latDir, abs(longitude), lonDir)
    }

    fun formatCameraTitle(make: String?, model: String?, focalLength: Double?): String? {
        val cleanMake = make?.trim().orEmpty()
        val cleanModel = model?.trim().orEmpty()
        val body = when {
            cleanMake.isEmpty() && cleanModel.isEmpty() -> null
            cleanModel.isEmpty() -> cleanMake
            cleanMake.isEmpty() -> cleanModel
            cleanModel.startsWith(cleanMake, ignoreCase = true) -> cleanModel
            else -> "$cleanMake $cleanModel"
        }
        val focal = focalLength?.takeIf { it > 0.0 }?.let { "${it.roundToInt()} mm" }
        return listOfNotNull(body, focal).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    fun formatCameraSpecs(exif: AssetExifInfo?): String? {
        if (exif == null) return null
        val aperture = exif.fNumber?.takeIf { it > 0.0 }?.let { f ->
            val formatted = if (abs(f - f.roundToInt()) < F_NUMBER_WHOLE_TOLERANCE) {
                f.roundToInt().toString()
            } else {
                String.format(Locale.US, "%.2f", f).trimEnd('0').trimEnd('.')
            }
            "ƒ/$formatted"
        }
        val exposure = exif.exposureTime?.trim()?.takeIf { it.isNotEmpty() }?.let { exp ->
            if (exp.endsWith("s", ignoreCase = true)) exp else "$exp s"
        }
        val iso = exif.iso?.takeIf { it > 0 }?.let { "ISO $it" }
        val dims = if (exif.exifImageWidth != null && exif.exifImageHeight != null) {
            "${exif.exifImageWidth} × ${exif.exifImageHeight}"
        } else {
            null
        }
        return listOfNotNull(aperture, exposure, iso, dims).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    fun formatDateTime(date: Date?, zone: ZoneId = ZoneId.systemDefault()): String? =
        date?.toInstant()?.atZone(zone)?.format(DATE_TIME_FORMATTER)

    fun formatRelativeAge(
        date: Date?,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val captured = date?.toInstant()?.atZone(zone)?.toLocalDate() ?: return null
        val days = ChronoUnit.DAYS.between(captured, today)
        val years = ChronoUnit.YEARS.between(captured, today)
        val months = ChronoUnit.MONTHS.between(captured, today)
        return when {
            days <= 0L -> "Today"
            days == 1L -> "Yesterday"
            years >= 1L && captured.month == today.month && captured.dayOfMonth == today.dayOfMonth ->
                if (years == 1L) "1 year ago today" else "$years years ago today"
            years >= 1L -> if (years == 1L) "1 year ago" else "$years years ago"
            months >= 1L -> if (months == 1L) "1 month ago" else "$months months ago"
            else -> "$days days ago"
        }
    }

    fun extractFolderPath(originalPath: String?): String? {
        val dir = originalPath?.trim()?.replace('\\', '/')
            ?.takeIf { it.contains('/') }
            ?.substringBeforeLast('/')
            ?.trimEnd('/')
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val prefix = INTERNAL_UPLOAD_PREFIXES.firstOrNull { dir.startsWith(it.trimEnd('/')) }
        return if (prefix != null) {
            dir.removePrefix(prefix.trimEnd('/')).trimStart('/').takeIf { it.isNotEmpty() }?.let { "/$it" }
        } else {
            if (dir.startsWith('/')) dir else "/$dir"
        }
    }
}
