package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.api.model.Asset
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val RECENT_WEEK_DAYS = 7L

internal data class SeasonalSpan(val month: String, val years: String)

/**
 * "Every December, 2018 – 2025" built from the seasonal sample's own dates. The sample holds one
 * asset per year, so the month plus the year range is the honest concrete summary.
 */
internal fun seasonalSpan(
    assets: List<Asset>,
    today: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): SeasonalSpan? {
    val dates = assets.mapNotNull { it.displayDate() }
    if (dates.isEmpty()) return null
    val month = today.month.getDisplayName(TextStyle.FULL, locale)
    return SeasonalSpan(month = month, years = yearRange(dates.map { it.year }))
}

/** "2018 – 2025", or just "2025" when all [years] are the same. */
internal fun yearRange(years: List<Int>): String =
    if (years.min() == years.max()) years.first().toString() else "${years.min()} – ${years.max()}"

internal fun countWithinLastWeek(assets: List<Asset>, today: LocalDate = LocalDate.now()): Int {
    val cutoff = today.minus(RECENT_WEEK_DAYS, ChronoUnit.DAYS)
    return assets.count { it.displayDate()?.isAfter(cutoff) == true }
}

private fun Asset.displayDate(): LocalDate? {
    val date = exifInfo?.dateTimeOriginal ?: fileCreatedAt ?: return null
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
}
