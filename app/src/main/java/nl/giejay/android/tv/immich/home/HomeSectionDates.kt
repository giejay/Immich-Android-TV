package nl.giejay.android.tv.immich.home

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val RECENT_WEEK_DAYS = 7L
private const val ON_THIS_DAY = "on_this_day"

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

/**
 * The years [memories] look back on, or null when no photo has a date. A birthday memory carries the
 * year of birth, so when there are only birthdays, the years come from the photos themselves.
 */
internal fun memoryYears(memories: List<Memory>): String? =
    memories.filter { it.type == ON_THIS_DAY }.map { it.data.year }
        .ifEmpty { memories.flatMap { it.assets }.mapNotNull { it.displayDate()?.year } }
        .takeIf { it.isNotEmpty() }
        ?.let(::yearRange)

internal fun countWithinLastWeek(assets: List<Asset>, today: LocalDate = LocalDate.now()): Int {
    val cutoff = today.minus(RECENT_WEEK_DAYS, ChronoUnit.DAYS)
    return assets.count { it.displayDate()?.isAfter(cutoff) == true }
}

private fun Asset.displayDate(): LocalDate? {
    val date = exifInfo?.dateTimeOriginal ?: fileCreatedAt ?: return null
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
}
