package nl.giejay.android.tv.immich.timeline

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.util.toSliderItem
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemViewHolder
import java.util.Date
import kotlin.math.roundToInt

private const val PLACEHOLDER_HEIGHT = 1000

/**
 * Bucket rows only carry a thin payload — materialize a partial [Asset] so slider construction
 * shares [Asset.toSliderItem] with full album/search assets.
 *
 * [AssetExifInfo] width/height are ratio placeholders (not real pixel dimensions) so aspect
 * helpers like panorama detection still work: of the EXIF data, the bucket API only has the place.
 */
fun TimelineAsset.toPartialAsset(): Asset = Asset(
    id = id,
    type = if (isImage) "IMAGE" else "VIDEO",
    deviceAssetId = null,
    exifInfo = partialExif(),
    fileCreatedAt = Date.from(fileCreatedAt.toInstant()),
    fileModifiedAt = null,
    albumName = null,
    people = null,
    tags = null,
    originalPath = null,
    originalFileName = null,
    isFavorite = isFavorite
)

fun TimelineAsset.toSliderItem(): SliderItem = toPartialAsset().toSliderItem()

fun TimelineAsset.toSliderItemViewHolder(): SliderItemViewHolder =
    SliderItemViewHolder(toSliderItem())

private fun TimelineAsset.partialExif(): AssetExifInfo {
    val height = PLACEHOLDER_HEIGHT.takeIf { ratio > 0.0 }
    return AssetExifInfo(
        exifImageWidth = height?.let { (it * ratio).roundToInt().coerceAtLeast(1) },
        exifImageHeight = height,
        city = city,
        country = country,
    )
}
