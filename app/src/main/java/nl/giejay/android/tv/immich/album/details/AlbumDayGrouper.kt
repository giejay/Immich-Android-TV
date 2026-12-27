package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.util.displayRatio
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private const val VIDEO_TYPE = "VIDEO"

@Immutable
data class AssetGridItem(
    val id: String,
    val thumbnailUrl: String?,
    val isVideo: Boolean = false,
    val isFavorite: Boolean = false,
    val contentDescription: String = "",
    /** Width / height; a photo of unknown size gets a square tile. */
    val ratio: Double = 1.0,
)

@Immutable
data class AssetDayGroup(
    val key: String,
    val dateLabel: String,
    val placeLabel: String?,
    val items: List<AssetGridItem>,
    /** Items of this day including those not loaded yet; null while that is unknown. */
    val itemCount: Int? = items.size,
)

object AlbumDayGrouper {

    fun group(
        assets: List<Asset>,
        groupByDay: Boolean,
        thumbnailUrlFor: (Asset) -> String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
        currentYear: Int = LocalDate.now(zoneId).year,
    ): List<AssetDayGroup> = when {
        assets.isEmpty() -> emptyList()
        !groupByDay -> listOf(
            AssetDayGroup(
                key = "all",
                dateLabel = "",
                placeLabel = null,
                items = assets.map { it.toGridItem(thumbnailUrlFor) },
            ),
        )
        else -> {
            val grouped = LinkedHashMap<LocalDate?, MutableList<Asset>>()
            assets.forEach { asset ->
                val day = dayOf(asset, zoneId)
                grouped.getOrPut(day) { mutableListOf() }.add(asset)
            }
            grouped.entries.map { (day, dayAssets) ->
                AssetDayGroup(
                    key = day?.toString() ?: "undated",
                    dateLabel = day?.let { formatDayHeader(it, currentYear, locale) }.orEmpty(),
                    placeLabel = mostCommonPlace(dayAssets),
                    items = dayAssets.map { it.toGridItem(thumbnailUrlFor) },
                )
            }
        }
    }

    /** The day [group] files [asset] under; null when it has no date. */
    private fun dayOf(asset: Asset, zoneId: ZoneId): LocalDate? =
        asset.effectiveDate()?.toLocalDate(zoneId)

    fun formatDateRange(
        assets: List<Asset>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String? {
        val dates = assets.mapNotNull { dayOf(it, zoneId) }
        val first = dates.minOrNull()
        val last = dates.maxOrNull()
        val fullFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
        return when {
            first == null || last == null -> null
            first == last -> first.format(fullFormatter)
            first.year == last.year && first.month == last.month ->
                "${first.dayOfMonth} – ${last.format(fullFormatter)}"
            first.year == last.year -> {
                val monthDayFormatter = DateTimeFormatter.ofPattern("d MMMM", locale)
                "${first.format(monthDayFormatter)} – ${last.format(fullFormatter)}"
            }
            else -> "${first.format(fullFormatter)} – ${last.format(fullFormatter)}"
        }
    }

    fun primaryLocation(assets: List<Asset>): String? {
        val locations = assets.mapNotNull { asset ->
            val city = asset.exifInfo?.city?.trim().orEmpty()
            val country = asset.exifInfo?.country?.trim().orEmpty()
            when {
                city.isNotEmpty() && country.isNotEmpty() -> "$city, $country"
                city.isNotEmpty() -> city
                country.isNotEmpty() -> country
                else -> null
            }
        }
        return locations.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    private fun mostCommonPlace(assets: List<Asset>): String? =
        assets.mapNotNull { it.exifInfo?.city?.trim()?.takeIf(String::isNotEmpty) }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

    private fun formatDayHeader(date: LocalDate, currentYear: Int, locale: Locale): String {
        val pattern = if (date.year == currentYear) "EEEE d MMMM" else "EEEE d MMMM yyyy"
        return date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    private fun Asset.effectiveDate(): Date? =
        exifInfo?.dateTimeOriginal ?: fileCreatedAt ?: fileModifiedAt

    private fun Date.toLocalDate(zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(time).atZone(zoneId).toLocalDate()

    private fun Asset.toGridItem(thumbnailUrlFor: (Asset) -> String?): AssetGridItem =
        AssetGridItem(
            id = id,
            thumbnailUrl = thumbnailUrlFor(this),
            isVideo = type.equals(VIDEO_TYPE, ignoreCase = true),
            isFavorite = isFavorite,
            contentDescription = exifInfo?.description ?: originalFileName ?: id,
            ratio = displayRatio() ?: 1.0,
        )
}
