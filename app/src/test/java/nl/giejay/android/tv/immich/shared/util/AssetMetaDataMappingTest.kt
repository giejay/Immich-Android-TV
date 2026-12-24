package nl.giejay.android.tv.immich.shared.util

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

class AssetMetaDataMappingTest {

    @Test
    fun `valueOf projects exif city and skips blank camera`() {
        val asset = Asset(
            id = "1",
            type = "IMAGE",
            deviceAssetId = null,
            exifInfo = AssetExifInfo(
                description = "desc",
                orientation = 1,
                exifImageWidth = 100,
                exifImageHeight = 200,
                city = "Oslo",
                country = "Norway",
                dateTimeOriginal = null,
                make = null,
                model = null
            ),
            fileCreatedAt = null,
            fileModifiedAt = null,
            albumName = "Trip",
            people = null,
            tags = null,
            originalPath = "/a",
            originalFileName = "a.jpg",
            isFavorite = false
        )

        assertEquals("Oslo", AssetMetaDataMapping.valueOf(asset, MetaDataType.CITY))
        assertEquals("Trip", AssetMetaDataMapping.valueOf(asset, MetaDataType.ALBUM_NAME))
        assertNull(AssetMetaDataMapping.valueOf(asset, MetaDataType.CAMERA))
    }

    @Test
    fun `providersFor uses static when inline value exists else detail provider`() {
        val asset = Asset(
            id = "2",
            type = "IMAGE",
            deviceAssetId = null,
            exifInfo = AssetExifInfo(
                description = null,
                orientation = 1,
                exifImageWidth = null,
                exifImageHeight = null,
                city = "Bergen",
                country = null,
                dateTimeOriginal = null,
                make = null,
                model = null
            ),
            fileCreatedAt = null,
            fileModifiedAt = null,
            albumName = null,
            people = null,
            tags = null,
            originalPath = null,
            originalFileName = null,
            isFavorite = false
        )

        val providers = AssetMetaDataMapping.providersFor(asset)
        assertTrue(providers[MetaDataType.CITY] is StaticMetaDataProvider)
        assertTrue(providers[MetaDataType.COUNTRY] is AssetDetailMetaDataProvider)
        assertTrue(providers[MetaDataType.ALBUM_NAME] is AlbumMetaDataProvider)
    }

    @Test
    fun showsDateAndTimeSeparatelyAndTogether() = withLocale(Locale.UK) {
        val asset = Asset(id = "3", type = "IMAGE", exifInfo = AssetExifInfo(dateTimeOriginal = april7At1405))

        assertEquals("Friday, 7th April 2006", AssetMetaDataMapping.valueOf(asset, MetaDataType.DATE))
        assertEquals("14:05:09", AssetMetaDataMapping.valueOf(asset, MetaDataType.TIME))
        assertEquals("Friday, 7th April 2006, 14:05", AssetMetaDataMapping.valueOf(asset, MetaDataType.DATE_TIME))
    }

    @Test
    fun writesDateAndTimeInTheLanguageOfTheDevice() = withLocale(Locale.GERMANY) {
        val asset = Asset(id = "4", type = "IMAGE", exifInfo = AssetExifInfo(dateTimeOriginal = april7At1405))

        assertEquals("Freitag, 7. April 2006, 14:05", AssetMetaDataMapping.valueOf(asset, MetaDataType.DATE_TIME))
    }

    @Test
    fun fallsBackToTheFileDateForDateAndTime() = withLocale(Locale.UK) {
        val asset = Asset(id = "5", type = "IMAGE", fileCreatedAt = april7At1405)

        assertEquals("Friday, 7th April 2006, 14:05", AssetMetaDataMapping.valueOf(asset, MetaDataType.DATE_TIME))
        assertNull(AssetMetaDataMapping.valueOf(Asset(id = "6", type = "IMAGE"), MetaDataType.DATE_TIME))
    }

    /** In the zone the app formats in, so the test does not depend on where it runs. */
    private val april7At1405: Date =
        Date.from(LocalDateTime.of(2006, 4, 7, 14, 5, 9).atZone(ZoneId.systemDefault()).toInstant())

    private fun withLocale(locale: Locale, block: () -> Unit) {
        val previous = Locale.getDefault()
        Locale.setDefault(locale)
        try {
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }
}
