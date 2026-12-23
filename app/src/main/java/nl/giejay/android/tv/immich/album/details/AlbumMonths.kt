package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the server's timeline says about the whole album, whatever pages the app has loaded.
 *
 * @property months every month the album has items in, with only the number of items
 * @property itemsByMonth the items themselves, for the months they were requested for; the key is
 * [TimeBucketSummary.timeBucket]
 */
data class AlbumMonths(
    val months: List<TimeBucketSummary>,
    val itemsByMonth: Map<String, List<TimelineAsset>> = emptyMap(),
) {
    val totalCount: Int get() = months.sumOf { it.count }

    val hasItemsOfEveryMonth: Boolean get() = months.all { hasItemsOf(it) }

    fun hasItemsOf(day: LocalDate): Boolean = monthOf(day)?.let { hasItemsOf(it) } ?: false

    fun hasItemsOf(month: TimeBucketSummary): Boolean = month.timeBucket in itemsByMonth

    /** Buckets are named after the first day of their month, with or without a time part. */
    fun monthOf(day: LocalDate): TimeBucketSummary? =
        months.find { it.timeBucket.startsWith(YearMonth.from(day).toString()) }
}

/**
 * Asks the server for what is still missing in [known]: first the months of the album, then the
 * items of one month (see [monthToRequest]).
 *
 * Counts are an extra, so a failed request returns what is known without it instead of an error.
 *
 * @param lastLoadedDay the day of the last item the app has loaded; null when there are no days
 */
suspend fun AlbumRepository.extendAlbumMonths(
    known: AlbumMonths?,
    albumId: String,
    favoritesOnly: Boolean,
    lastLoadedDay: LocalDate?,
): AlbumMonths? {
    val album = known ?: requestMonths(albumId, favoritesOnly)
    val month = album?.monthToRequest(lastLoadedDay) ?: return album
    return loadAlbumMonth(albumId, month.timeBucket, favoritesOnly).fold(
        ifLeft = { album },
        ifRight = { items -> album.copy(itemsByMonth = album.itemsByMonth + (month.timeBucket to items)) },
    )
}

/** Null when the request failed or the server reports no months. */
private suspend fun AlbumRepository.requestMonths(albumId: String, favoritesOnly: Boolean): AlbumMonths? {
    val months = loadAlbumMonths(albumId, favoritesOnly).getOrNull().orEmpty()
    return if (months.isEmpty()) null else AlbumMonths(months)
}

/** The month whose items are worth a request, or null when its items are already there. */
private fun AlbumMonths.monthToRequest(lastLoadedDay: LocalDate?): TimeBucketSummary? {
    val month = if (months.size == 1) {
        // One request then lists the whole album, which gives exact numbers of photos and videos.
        months.single()
    } else {
        // The last loaded day may continue on the next page, so its month completes that day.
        lastLoadedDay?.let { monthOf(it) }
    }
    return month?.takeUnless { hasItemsOf(it) }
}
