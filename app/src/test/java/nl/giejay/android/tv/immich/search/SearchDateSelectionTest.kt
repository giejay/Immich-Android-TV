package nl.giejay.android.tv.immich.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class SearchDateSelectionTest {
    private val today = LocalDate.of(2026, 12, 18)

    private fun filtersFor(range: DateRange) = PhotoSearchFilters(from = range.from, to = range.to)

    @Test
    fun yearRangeCoversTheWholeYearInclusive() {
        assertThat(yearRange(2024)).isEqualTo(DateRange("2024-01-01", "2024-12-31"))
    }

    @Test
    fun monthRangeEndsOnTheLastDayIncludingLeapFebruary() {
        assertThat(monthRange(2024, 2)).isEqualTo(DateRange("2024-02-01", "2024-02-29"))
    }

    @Test
    fun noDatesMeansNoSelection() {
        assertThat(dateSelection(PhotoSearchFilters(), today)).isEqualTo(DateSelection.None)
    }

    @Test
    fun recognisesAPickedYearAndMonth() {
        assertThat(dateSelection(filtersFor(yearRange(2024)), today)).isEqualTo(DateSelection.Year(2024))
        assertThat(dateSelection(filtersFor(monthRange(2024, 6)), today)).isEqualTo(DateSelection.Month(2024, 6))
    }

    @Test
    fun lastYearPresetShowsAsThatYearSoAMonthCanNarrowIt() {
        val lastYear = DatePreset.LAST_YEAR.range(today)
        assertThat(dateSelection(filtersFor(lastYear), today)).isEqualTo(DateSelection.Year(2025))
    }

    @Test
    fun recognisesRollingPresets() {
        val past7 = DatePreset.LAST_7_DAYS.range(today)
        assertThat(past7).isEqualTo(DateRange("2026-12-12", "2026-12-18"))
        assertThat(dateSelection(filtersFor(past7), today)).isEqualTo(DateSelection.Preset(DatePreset.LAST_7_DAYS))
        assertThat(dateSelection(filtersFor(DatePreset.TODAY.range(today)), today))
            .isEqualTo(DateSelection.Preset(DatePreset.TODAY))
    }

    @Test
    fun anyOtherRangeIsCustom() {
        val filters = PhotoSearchFilters(from = "2020-03-04", to = "2020-05-06")
        assertThat(dateSelection(filters, today)).isEqualTo(DateSelection.Custom("2020-03-04", "2020-05-06"))
    }

    @Test
    fun monthAppliesToThePickedYearOrElseTheCurrentYear() {
        assertThat(toggleMonth(DateSelection.Year(2024), 6, today)).isEqualTo(monthRange(2024, 6))
        assertThat(toggleMonth(DateSelection.Month(2023, 1), 6, today)).isEqualTo(monthRange(2023, 6))
        assertThat(toggleMonth(DateSelection.None, 6, today)).isEqualTo(monthRange(2026, 6))
    }

    @Test
    fun pickingTheSelectedMonthAgainWidensToTheWholeYear() {
        assertThat(toggleMonth(DateSelection.Month(2024, 6), 6, today)).isEqualTo(yearRange(2024))
    }
}
