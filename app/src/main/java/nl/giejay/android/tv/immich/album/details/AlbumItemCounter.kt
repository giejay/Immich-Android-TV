package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import java.time.LocalDate
import java.time.ZoneId

private const val VIDEO_TYPE = "VIDEO"

/**
 * Counts the items of an album of which only the first pages ([assets]) are loaded, by adding the
 * items that [months] knows about. Once everything is loaded the loaded items are the exact answer.
 */
class AlbumItemCounter(
    private val assets: List<Asset>,
    private val hasMore: Boolean,
    private val contentType: ContentType,
    private val months: AlbumMonths?,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    private val notLoaded: List<TimelineAsset> by lazy {
        val loadedIds = assets.mapTo(HashSet()) { it.id }
        months?.loaded.orEmpty().values.flatten().filter { it.id !in loadedIds && it.matches(contentType) }
    }

    fun albumCount(): AlbumItemCount = when {
        !hasMore -> photosAndVideos(emptyList())
        months == null -> AlbumItemCount.AtLeast(assets.size)
        months.isFullyLoaded -> photosAndVideos(notLoaded)
        contentType == ContentType.ALL -> AlbumItemCount.Items(maxOf(months.itemCount, assets.size))
        else -> AlbumItemCount.AtLeast(assets.size)
    }

    /**
     * [groups] with the count of the last loaded day corrected: later pages can hold more of that
     * day. Its count is null when the server's month is not known.
     */
    fun withLastDayCount(groups: List<AssetDayGroup>): List<AssetDayGroup> {
        val lastDay = assets.lastOrNull()?.takeIf { hasMore }?.let { AlbumDayGrouper.dayOf(it, zoneId) }
            ?: return groups
        return groups.map { group ->
            if (group.key == lastDay.toString()) group.copy(itemCount = countOf(lastDay, group)) else group
        }
    }

    private fun countOf(day: LocalDate, group: AssetDayGroup): Int? {
        if (months?.isLoaded(day) != true) return null
        return group.items.size + notLoaded.count { it.fileCreatedAt.atZoneSameInstant(zoneId).toLocalDate() == day }
    }

    private fun photosAndVideos(extra: List<TimelineAsset>): AlbumItemCount.PhotosAndVideos {
        val videos = assets.count { it.type.equals(VIDEO_TYPE, ignoreCase = true) } + extra.count { !it.isImage }
        return AlbumItemCount.PhotosAndVideos(photos = assets.size + extra.size - videos, videos = videos)
    }
}

private fun TimelineAsset.matches(contentType: ContentType): Boolean = when (contentType) {
    ContentType.ALL -> true
    ContentType.IMAGE -> isImage
    ContentType.VIDEO -> !isImage
}
