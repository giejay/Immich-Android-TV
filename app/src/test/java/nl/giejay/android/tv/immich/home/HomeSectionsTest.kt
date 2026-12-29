package nl.giejay.android.tv.immich.home

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.MemoryData
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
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

    private fun testAsset(id: String): Asset = Asset(id = id, type = "IMAGE")

    private fun memory(year: Int, vararg assets: Asset, type: String = "on_this_day") =
        Memory(id = "$type-$year", type = type, memoryAt = Date(0), data = MemoryData(year), assets = assets.toList())

    private fun memoriesCard(vararg memories: Memory) = buildHomeSections(
        layout = HomeLayoutDefaults.defaultLayout(),
        snapshot = HomeSnapshot(memories = memories.toList()),
        hostName = "https://photos.example.com",
        loadEdited = false,
    ).firstOrNull { it.sectionId == HomeSection.MEMORIES.name }?.cards?.single()

    @Test
    fun memoriesTileCoversEveryYear() {
        val card = memoriesCard(
            memory(2025, testAsset("a"), testAsset("b")),
            memory(2024),
            memory(2011, testAsset("c")),
        )!!

        assertThat(card.title).isEqualTo("2011 \u2013 2025")
        assertThat(card.subtitle).isEqualTo("3")
        assertThat(card.badge).isNull()
        assertThat(card.thumbnailUrl).contains("/api/assets/a/thumbnail")
    }

    @Test
    fun memoriesTileNamesTheCityOfASingleMemory() {
        val inParis = Asset(id = "a", type = "IMAGE", exifInfo = AssetExifInfo(city = "Paris"))

        val card = memoriesCard(memory(2024), memory(2022, inParis))!!

        assertThat(card.title).isEqualTo("Paris")
        assertThat(card.badge).isEqualTo("2022")
    }

    @Test
    fun memoriesTileIgnoresTheYearOfBirthAndCountsAPhotoOnce() {
        val card = memoriesCard(
            memory(2025, testAsset("a")),
            memory(1985, testAsset("a"), testAsset("b"), type = "birthday"),
        )!!

        assertThat(card.title).isEqualTo("2025")
        assertThat(card.subtitle).isEqualTo("2")
    }

    @Test
    fun memoriesTileShowsTheYearsOfThePhotosWhenThereAreOnlyBirthdays() {
        val card = memoriesCard(
            memory(
                1985,
                assetWithExifDate("a", LocalDate.of(2024, 5, 1)),
                assetWithExifDate("b", LocalDate.of(2019, 5, 1)),
                type = "birthday",
            ),
            memory(2010, assetWithExifDate("c", LocalDate.of(2021, 5, 1)), type = "birthday"),
        )!!

        assertThat(card.title).isEqualTo("2019 \u2013 2024")
        assertThat(card.badge).isNull()
    }

    @Test
    fun memoriesTileLeavesOutTheYearOfABirthdayWithoutPhotoDates() {
        val inParis = Asset(id = "a", type = "IMAGE", exifInfo = AssetExifInfo(city = "Paris"))

        val card = memoriesCard(memory(1985, inParis, type = "birthday"))!!

        assertThat(card.title).isEqualTo("Paris")
        assertThat(card.badge).isNull()
    }

    @Test
    fun memoriesTileIsLeftOutWithoutPhotos() {
        assertThat(memoriesCard(memory(2025))).isNull()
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

    @Test
    fun tileBackdropsAvoidReusingRecentAndSeasonalThumbnailsWhenAlternativesExist() {
        val snapshot = HomeSnapshot(
            recentAssets = listOf(
                testAsset("recent-1"),
                testAsset("recent-2"),
                testAsset("recent-3"),
                testAsset("recent-4"),
            ),
            randomAssets = listOf(testAsset("random-1")),
            seasonalAssets = listOf(testAsset("seasonal-1"), testAsset("seasonal-2")),
            folderPaths = listOf("/photos/2026"),
        )
        val sections = buildHomeSections(
            layout = HomeLayoutDefaults.defaultLayout(),
            snapshot = snapshot,
            hostName = "https://photos.example.com",
            loadEdited = false,
            screensaver = ScreensaverTileConfig(),
        )

        val foldersBackdrop = sections.first { it.sectionId == HomeSection.FOLDERS.name }.backdropUrl
        val settingsBackdrop = sections.first { it.sectionId == HomeSection.SETTINGS.name }.backdropUrl

        assertThat(foldersBackdrop).contains("/api/assets/recent-4/thumbnail")
        assertThat(settingsBackdrop).contains("/api/assets/seasonal-2/thumbnail")
    }

    @Test
    fun settingsBackdropUsesNonBlankScreensaverAlbumCoverWhenInAlbumsMode() {
        val snapshot = HomeSnapshot(
            albums = listOf(
                Album(
                    id = "alb-blank",
                    albumName = "Empty",
                    albumThumbnailAssetId = "",
                    updatedAt = Date(0),
                    assetCount = 0,
                ),
                Album(
                    id = "alb-cover",
                    albumName = "Vacation",
                    albumThumbnailAssetId = "cov-1",
                    updatedAt = Date(0),
                    assetCount = 4,
                ),
            ),
            recentAssets = listOf(testAsset("recent-1")),
        )
        val sections = buildHomeSections(
            layout = HomeLayoutDefaults.defaultLayout(),
            snapshot = snapshot,
            hostName = "https://photos.example.com",
            loadEdited = false,
            screensaver = ScreensaverTileConfig(
                type = ScreenSaverType.ALBUMS,
                albums = setOf("alb-blank", "alb-cover"),
            ),
        )

        val settingsBackdrop = sections.first { it.sectionId == HomeSection.SETTINGS.name }.backdropUrl
        assertThat(settingsBackdrop).contains("/api/assets/cov-1/thumbnail")
    }
}
