package nl.giejay.android.tv.immich.album.details

import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the server's timeline says about the whole album: the item count of every month, and the
 * items themselves for the months in [loaded] (keyed by [TimeBucketSummary.timeBucket]).
 */
data class AlbumMonths(
    val months: List<TimeBucketSummary>,
    val loaded: Map<String, List<TimelineAsset>> = emptyMap(),
) {
    val itemCount: Int get() = months.sumOf { it.count }

    val isFullyLoaded: Boolean get() = months.all { it.timeBucket in loaded }

    fun isLoaded(day: LocalDate): Boolean = monthOf(day)?.timeBucket in loaded

    /** Buckets are named after the first day of their month, with or without a time part. */
    fun monthOf(day: LocalDate): TimeBucketSummary? =
        months.find { it.timeBucket.startsWith(YearMonth.from(day).toString()) }
}

/**
 * Extends [known] with the month that [lastLoadedDay] falls in, because that day may continue on a
 * page that is not loaded yet. An album within one month gets that month even without a day.
 *
 * Counts are an extra, so a failed request leaves out what it would have added instead of failing.
 */
suspend fun AlbumRepository.extendAlbumMonths(
    known: AlbumMonths?,
    albumId: String,
    favoritesOnly: Boolean,
    lastLoadedDay: LocalDate?,
): AlbumMonths? {
    val album = known ?: loadAlbumMonths(albumId, favoritesOnly).getOrNull()
        ?.takeIf { it.isNotEmpty() }
        ?.let { AlbumMonths(it) }
    val month = album?.monthToLoad(lastLoadedDay) ?: return album
    return loadAlbumMonth(albumId, month.timeBucket, favoritesOnly).fold(
        ifLeft = { album },
        ifRight = { assets -> album.copy(loaded = album.loaded + (month.timeBucket to assets)) },
    )
}

private fun AlbumMonths.monthToLoad(lastLoadedDay: LocalDate?): TimeBucketSummary? =
    (months.singleOrNull() ?: lastLoadedDay?.let(::monthOf))?.takeIf { it.timeBucket !in loaded }
