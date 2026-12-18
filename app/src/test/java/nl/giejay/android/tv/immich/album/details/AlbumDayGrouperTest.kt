package nl.giejay.android.tv.immich.album.details

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

class AlbumDayGrouperTest {

    private fun dateOf(year: Int, month: Int, day: Int): Date =
        Date.from(LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant())

    @Test
    fun groupsAssetsByDayWithMostFrequentCityAndFormatsDateRange() {
        val assets = listOf(
            Asset(
                id = "1",
                type = "IMAGE",
                exifInfo = AssetExifInfo(
                    city = "Longs Peak",
                    country = "USA",
                    dateTimeOriginal = dateOf(2023, 6, 17),
                ),
            ),
            Asset(
                id = "2",
                type = "VIDEO",
                isFavorite = true,
                exifInfo = AssetExifInfo(
                    city = "Longs Peak",
                    country = "USA",
                    dateTimeOriginal = dateOf(2023, 6, 17),
                ),
            ),
            Asset(
                id = "3",
                type = "IMAGE",
                exifInfo = AssetExifInfo(
                    city = "Estes Park",
                    country = "USA",
                    dateTimeOriginal = dateOf(2023, 6, 18),
                ),
            ),
        )

        val groups = AlbumDayGrouper.group(
            assets = assets,
            groupByDay = true,
            thumbnailUrlFor = { "thumb://${it.id}" },
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
            currentYear = 2023,
        )

        assertThat(groups).hasSize(2)
        assertThat(groups[0].dateLabel).isEqualTo("Saturday 17 June")
        assertThat(groups[0].placeLabel).isEqualTo("Longs Peak")
        assertThat(groups[0].items.map { it.id }).containsExactly("1", "2").inOrder()
        assertThat(groups[0].items[1].isVideo).isTrue()
        assertThat(groups[0].items[1].isFavorite).isTrue()

        assertThat(groups[1].dateLabel).isEqualTo("Sunday 18 June")
        assertThat(groups[1].placeLabel).isEqualTo("Estes Park")

        assertThat(AlbumDayGrouper.formatDateRange(assets, ZoneOffset.UTC, Locale.US))
            .isEqualTo("17 – 18 June 2023")
        assertThat(AlbumDayGrouper.primaryLocation(assets)).isEqualTo("Longs Peak, USA")
    }

    @Test
    fun returnsFlatGroupWhenGroupByDayIsFalse() {
        val assets = listOf(
            Asset(id = "1", type = "IMAGE", fileCreatedAt = dateOf(2023, 6, 17)),
            Asset(id = "2", type = "IMAGE", fileCreatedAt = dateOf(2023, 6, 18)),
        )

        val groups = AlbumDayGrouper.group(
            assets = assets,
            groupByDay = false,
            thumbnailUrlFor = { null },
            zoneId = ZoneOffset.UTC,
        )

        assertThat(groups).hasSize(1)
        assertThat(groups.single().dateLabel).isEmpty()
        assertThat(groups.single().items.map { it.id }).containsExactly("1", "2").inOrder()
    }
}
