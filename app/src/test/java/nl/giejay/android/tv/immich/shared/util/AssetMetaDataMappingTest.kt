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

    @Test
    fun showsTheCameraSettingsOfAPhoto() {
        val exif = AssetExifInfo(
            lensModel = "FE 24-70mm F2.8 GM II",
            focalLength = 35.0,
            fNumber = 2.8,
            exposureTime = "1/250",
            iso = 400,
        )
        val asset = Asset(id = "7", type = "IMAGE", exifInfo = exif)

        assertEquals("FE 24-70mm F2.8 GM II", AssetMetaDataMapping.valueOf(asset, MetaDataType.LENS))
        assertEquals("35 mm", AssetMetaDataMapping.valueOf(asset, MetaDataType.FOCAL_LENGTH))
        assertEquals("ƒ/2.8", AssetMetaDataMapping.valueOf(asset, MetaDataType.APERTURE))
        assertEquals("1/250 s", AssetMetaDataMapping.valueOf(asset, MetaDataType.SHUTTER_SPEED))
        assertEquals("ISO 400", AssetMetaDataMapping.valueOf(asset, MetaDataType.ISO))
    }

    @Test
    fun combinesTheCameraSettingsAPhotoHas() {
        val exif = AssetExifInfo(focalLength = 35.0, fNumber = 2.8, exposureTime = "1/250", iso = 400)
        val complete = Asset(id = "10", type = "IMAGE", exifInfo = exif)
        val partial = Asset(id = "11", type = "IMAGE", exifInfo = exif.copy(fNumber = null, iso = 0))

        assertEquals(
            "ƒ/2.8 1/250s ISO400 35mm",
            AssetMetaDataMapping.valueOf(complete, MetaDataType.CAMERA_SETTINGS),
        )
        assertEquals("1/250s 35mm", AssetMetaDataMapping.valueOf(partial, MetaDataType.CAMERA_SETTINGS))
    }

    @Test
    fun skipsCameraSettingsThePhotoDoesNotHave() {
        val unknown = AssetExifInfo(lensModel = " ", focalLength = 0.0, fNumber = 0.0, exposureTime = "", iso = 0)

        listOf(unknown, AssetExifInfo(), null).forEach { exif ->
            val asset = Asset(id = "8", type = "IMAGE", exifInfo = exif)
            CAMERA_SETTINGS.forEach { assertNull(AssetMetaDataMapping.valueOf(asset, it)) }
        }
    }

    @Test
    fun fetchesCameraSettingsMissingFromTheListing() {
        val providers = AssetMetaDataMapping.providersFor(Asset(id = "9", type = "IMAGE"))

        CAMERA_SETTINGS.forEach { assertTrue(providers[it] is AssetDetailMetaDataProvider) }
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

    private companion object {
        val CAMERA_SETTINGS = listOf(
            MetaDataType.CAMERA_SETTINGS,
            MetaDataType.LENS,
            MetaDataType.FOCAL_LENGTH,
            MetaDataType.APERTURE,
            MetaDataType.SHUTTER_SPEED,
            MetaDataType.ISO,
        )
    }
}
