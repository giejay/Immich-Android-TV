package nl.giejay.android.tv.immich.shared.util

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.mediaslider.model.MetaDataProvider
import nl.giejay.mediaslider.model.MetaDataType
import nl.giejay.mediaslider.model.StaticMetaDataProvider
import java.util.Date

/**
 * Single place to map an [Asset] onto slider [MetaDataType] values / providers.
 * Add new metadata fields here — not in [Asset.toSliderItem] and not in
 * [AssetDetailMetaDataProvider].
 */
object AssetMetaDataMapping {

    /**
     * Maps each supported [MetaDataType] to a lambda that extracts its string value
     * from an [Asset]. This defines both the available fields and their order.
     */
    private val MAPPINGS: Map<MetaDataType, (Asset) -> String?> = mapOf(
        MetaDataType.DATE to { asset -> asset.takenAt()?.let { formatAssetDate(it) } },
        MetaDataType.DATE_TIME to { asset -> asset.takenAt()?.let { formatAssetDateTime(it) } },
        MetaDataType.CITY to { it.exifInfo?.city },
        MetaDataType.COUNTRY to { it.exifInfo?.country },
        MetaDataType.DESCRIPTION to { it.exifInfo?.description },
        MetaDataType.FILENAME to { it.originalFileName },
        MetaDataType.PEOPLE to { asset ->
            asset.people
                ?.mapNotNull { it.name }
                ?.filter { it.isNotBlank() }
                ?.joinToString(", ")
                ?.ifBlank { null }
        },
        MetaDataType.FILEPATH to { it.originalPath },
        MetaDataType.CAMERA to { asset ->
            listOfNotNull(asset.exifInfo?.make, asset.exifInfo?.model)
                .joinToString(" ")
                .ifBlank { null }
        },
        MetaDataType.CAMERA_SETTINGS to { formatCameraSettings(it.exifInfo) },
        MetaDataType.LENS to { it.exifInfo?.lensModel?.ifBlank { null } },
        MetaDataType.FOCAL_LENGTH to { formatFocalLength(it.exifInfo?.focalLength) },
        MetaDataType.APERTURE to { formatAperture(it.exifInfo?.fNumber) },
        MetaDataType.SHUTTER_SPEED to { formatShutterSpeed(it.exifInfo?.exposureTime) },
        MetaDataType.ISO to { formatIso(it.exifInfo?.iso) },
        MetaDataType.ALBUM_NAME to { it.albumName?.ifBlank { null } },
        MetaDataType.TIME to { asset -> asset.takenAt()?.let { formatAssetTime(it) } },
        MetaDataType.CURRENT_DATE to { null },
    )

    /**
     * Project a loaded/partial [Asset] to a display string for [field], without network.
     * Returns null when the asset does not carry that field yet.
     */
    fun valueOf(asset: Asset, field: MetaDataType): String? =
        MAPPINGS[field]?.invoke(asset)

    /**
     * Build providers for [Asset.toSliderItem]: static when [valueOf] is known, else lazy
     * detail fetch ([AssetDetailMetaDataProvider]) or album list lookup.
     */
    fun providersFor(asset: Asset): Map<MetaDataType, MetaDataProvider> =
        MAPPINGS.keys.associateWith { field ->
            val inline = valueOf(asset, field)
            when {
                inline != null -> StaticMetaDataProvider(inline)
                field == MetaDataType.ALBUM_NAME -> AlbumMetaDataProvider(asset.id)
                field == MetaDataType.CURRENT_DATE -> DateMetaDataProvider()
                else -> AssetDetailMetaDataProvider(asset.id, field)
            }
        }
}

private fun Asset.takenAt(): Date? = exifInfo?.dateTimeOriginal ?: fileCreatedAt ?: fileModifiedAt
