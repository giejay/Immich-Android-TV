package nl.giejay.android.tv.immich.home

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

class HomeSectionsTest {

    private fun assetWithExifDate(id: String, date: LocalDate): Asset {
        val instant = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        return Asset(
            id = id,
            type = "IMAGE",
            exifInfo = AssetExifInfo(dateTimeOriginal = Date.from(instant)),
        )
    }

    @Test
    fun seasonalSpanReturnsNullWhenEmpty() {
        assertThat(seasonalSpan(emptyList(), today = LocalDate.of(2026, 12, 7))).isNull()
    }

    @Test
    fun seasonalSpanFormatsSingleYearAndUsesTodayMonth() {
        val assets = listOf(assetWithExifDate("1", LocalDate.of(2024, 11, 30)))

        val span = seasonalSpan(
            assets = assets,
            today = LocalDate.of(2026, 12, 7),
            locale = Locale.US,
        )

        assertThat(span).isEqualTo(SeasonalSpan(month = "December", years = "2024"))
    }

    @Test
    fun seasonalSpanFormatsSortedDistinctYearRange() {
        val assets = listOf(
            assetWithExifDate("1", LocalDate.of(2025, 12, 5)),
            assetWithExifDate("2", LocalDate.of(2019, 12, 1)),
            assetWithExifDate("3", LocalDate.of(2025, 12, 10)),
        )

        val span = seasonalSpan(
            assets = assets,
            today = LocalDate.of(2026, 12, 7),
            locale = Locale.US,
        )

        assertThat(span).isEqualTo(SeasonalSpan(month = "December", years = "2019 – 2025"))
    }

    @Test
    fun countWithinLastWeekIncludesAssetsWithinSevenDays() {
        val today = LocalDate.of(2026, 12, 7)
        val assets = listOf(
            assetWithExifDate("in-range-1", LocalDate.of(2026, 12, 7)),
            assetWithExifDate("in-range-2", LocalDate.of(2026, 12, 1)),
            assetWithExifDate("boundary", LocalDate.of(2026, 11, 30)),
            assetWithExifDate("old", LocalDate.of(2026, 10, 1)),
        )

        assertThat(countWithinLastWeek(assets, today = today)).isEqualTo(2)
    }
}
