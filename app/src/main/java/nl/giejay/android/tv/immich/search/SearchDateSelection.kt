package nl.giejay.android.tv.immich.search

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import java.time.LocalDate
import java.time.YearMonth

/** One-press date ranges at the top of the Date sheet. */
internal enum class DatePreset(@StringRes val title: Int) {
    ANY(R.string.search_date_any),
    TODAY(R.string.search_date_today),
    LAST_7_DAYS(R.string.search_date_last_7_days),
    LAST_30_DAYS(R.string.search_date_last_30_days),
    THIS_YEAR(R.string.search_date_this_year),
    LAST_YEAR(R.string.search_date_last_year),
}

/** How many years the Date sheet offers, counting back from the current year. */
internal const val DATE_YEAR_CHOICES = 25

private const val LAST_7_DAYS_OFFSET = 6L
private const val LAST_30_DAYS_OFFSET = 29L

/** An inclusive `yyyy-MM-dd` range as stored in [PhotoSearchFilters.from] and [PhotoSearchFilters.to]. */
internal data class DateRange(val from: String, val to: String) {
    fun matches(filters: PhotoSearchFilters) = filters.from == from && filters.to == to
}

internal fun DatePreset.range(today: LocalDate): DateRange = when (this) {
    DatePreset.ANY -> DateRange("", "")
    DatePreset.TODAY -> DateRange(today.toString(), today.toString())
    DatePreset.LAST_7_DAYS -> DateRange(today.minusDays(LAST_7_DAYS_OFFSET).toString(), today.toString())
    DatePreset.LAST_30_DAYS -> DateRange(today.minusDays(LAST_30_DAYS_OFFSET).toString(), today.toString())
    DatePreset.THIS_YEAR -> DateRange(today.withDayOfYear(1).toString(), today.toString())
    DatePreset.LAST_YEAR -> yearRange(today.year - 1)
}

internal fun yearRange(year: Int): DateRange {
    val start = LocalDate.ofYearDay(year, 1)
    return DateRange(start.toString(), start.plusYears(1).minusDays(1).toString())
}

internal fun monthRange(year: Int, month: Int): DateRange {
    val yearMonth = YearMonth.of(year, month)
    return DateRange(yearMonth.atDay(1).toString(), yearMonth.atEndOfMonth().toString())
}

/** What the stored range means to the user, so chips and labels can show it the way it was picked. */
internal sealed interface DateSelection {
    data object None : DateSelection
    data class Preset(val preset: DatePreset) : DateSelection
    data class Year(val year: Int) : DateSelection
    data class Month(val year: Int, val month: Int) : DateSelection
    data class Custom(val from: String, val to: String) : DateSelection
}

/**
 * Whole years and months win over presets: "Last year" and the previous year's chip store the same
 * range, and the year chip is the one the user can narrow down with a month.
 */
internal fun dateSelection(filters: PhotoSearchFilters, today: LocalDate): DateSelection {
    if (filters.from.isBlank() && filters.to.isBlank()) return DateSelection.None
    val start = runCatching { LocalDate.parse(filters.from) }.getOrNull()
    val wholeYear = start?.let { yearRange(it.year).matches(filters) } == true
    val wholeMonth = start?.let { monthRange(it.year, it.monthValue).matches(filters) } == true
    val preset = DatePreset.entries.firstOrNull { it != DatePreset.ANY && it.range(today).matches(filters) }
    return when {
        start != null && wholeYear -> DateSelection.Year(start.year)
        start != null && wholeMonth -> DateSelection.Month(start.year, start.monthValue)
        preset != null -> DateSelection.Preset(preset)
        else -> DateSelection.Custom(filters.from, filters.to)
    }
}

/** The year the month chips apply to: the picked year or month's year, otherwise the current year. */
internal fun DateSelection.yearForMonths(today: LocalDate): Int = when (this) {
    is DateSelection.Year -> year
    is DateSelection.Month -> year
    else -> today.year
}

/** Picking the selected month again widens the range back to its whole year. */
internal fun toggleMonth(selection: DateSelection, month: Int, today: LocalDate): DateRange {
    val year = selection.yearForMonths(today)
    return if (selection == DateSelection.Month(year, month)) yearRange(year) else monthRange(year, month)
}
