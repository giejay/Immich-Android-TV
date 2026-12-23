package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import java.time.LocalDate
import java.time.ZoneId

private const val VIDEO_TYPE = "VIDEO"

/**
 * Counts the items of an album while the app has only loaded its first pages.
 *
 * Example: an album of 120 photos opens with 50 of them loaded. [months] comes from the server and
 * says how many items the album has per month. For some months it also lists every item, which is
 * the only way to tell photos from videos or to count a single day.
 *
 * @param loadedAssets the items on the pages the app has loaded so far
 * @param hasMorePages whether the album has pages that are not loaded yet
 * @param months null while the server has not answered, or when that request failed
 */
class AlbumItemCounter(
    private val loadedAssets: List<Asset>,
    private val hasMorePages: Boolean,
    private val contentType: ContentType,
    private val months: AlbumMonths?,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    /** Items the server listed that are on a page the app has not loaded yet. */
    private val itemsOnLaterPages: List<TimelineAsset> by lazy {
        val loadedIds = loadedAssets.mapTo(HashSet()) { it.id }
        months?.itemsByMonth.orEmpty().values.flatten()
            .filter { it.id !in loadedIds && it.matches(contentType) }
    }

    /** The best answer that is known now, from an exact count down to "at least this many". */
    fun albumCount(): AlbumItemCount = when {
        // The whole album is in the app, so nothing needs to be added.
        !hasMorePages -> countWith(laterItems = emptyList())

        months == null -> AlbumItemCount.AtLeast(loadedAssets.size)

        // Every item is listed, so the ones on later pages can be counted by type.
        months.hasItemsOfEveryMonth -> countWith(laterItems = itemsOnLaterPages)

        // Only the number per month is known, and that does not separate photos from videos.
        contentType == ContentType.ALL -> AlbumItemCount.Items(maxOf(months.totalCount, loadedAssets.size))

        // With a photo or video filter that number would include the wrong items.
        else -> AlbumItemCount.AtLeast(loadedAssets.size)
    }

    private fun countWith(laterItems: List<TimelineAsset>): AlbumItemCount.PhotosAndVideos {
        val loadedVideos = loadedAssets.count { it.type.equals(VIDEO_TYPE, ignoreCase = true) }
        val laterVideos = laterItems.count { !it.isImage }
        return AlbumItemCount.PhotosAndVideos(
            photos = (loadedAssets.size - loadedVideos) + (laterItems.size - laterVideos),
            videos = loadedVideos + laterVideos,
        )
    }

    /**
     * Corrects the count of the last loaded day in [groups]. The page can end halfway that day, so
     * its other items may be on the next page. Earlier days are complete.
     */
    fun withLastDayCount(groups: List<AssetDayGroup>): List<AssetDayGroup> {
        val lastAsset = if (hasMorePages) loadedAssets.lastOrNull() else null
        val lastDay = lastAsset?.let { AlbumDayGrouper.dayOf(it, zoneId) } ?: return groups
        return groups.map { group ->
            if (group.key == lastDay.toString()) {
                group.copy(itemCount = countOfDay(lastDay, loadedCount = group.items.size))
            } else {
                group
            }
        }
    }

    /** Null when the server has not listed the items of that month, so the count is unknown. */
    private fun countOfDay(day: LocalDate, loadedCount: Int): Int? {
        if (months?.hasItemsOf(day) != true) return null
        return loadedCount + itemsOnLaterPages.count { it.dayIn(zoneId) == day }
    }
}

private fun TimelineAsset.dayIn(zoneId: ZoneId): LocalDate =
    fileCreatedAt.atZoneSameInstant(zoneId).toLocalDate()

private fun TimelineAsset.matches(contentType: ContentType): Boolean = when (contentType) {
    ContentType.ALL -> true
    ContentType.IMAGE -> isImage
    ContentType.VIDEO -> !isImage
}
