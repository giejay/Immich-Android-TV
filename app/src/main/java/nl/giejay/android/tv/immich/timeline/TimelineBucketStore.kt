package nl.giejay.android.tv.immich.timeline

import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import java.time.LocalDate
import java.time.YearMonth

private const val DATE_PREFIX_LEN = 10
private const val MONTH_PREFIX_LEN = 7
private const val NEIGHBOR_BUCKET_MIN_ASSETS = 30

/** Immutable store of newest-first timeline month buckets and their lazily loaded assets. */
internal data class TimelineBucketStore(
    val buckets: List<TimeBucketSummary> = emptyList(),
    val loadedAssets: Map<String, List<TimelineAsset>> = emptyMap(),
) {

    fun orderedLoadedAssets(): List<TimelineAsset> =
        buckets.flatMap { loadedAssets[it.timeBucket].orEmpty() }

    fun resolveBucketKey(monthKey: String): String? {
        val target = parseYearMonth(monthKey) ?: return null
        return buckets.firstOrNull { parseYearMonth(it.timeBucket) == target }?.timeBucket
    }

    fun bucketKeyForAsset(assetId: String): String? =
        loadedAssets.entries.firstOrNull { (_, assets) ->
            assets.any { it.id == assetId }
        }?.key

    fun nextBucketAfter(bucketKey: String): TimeBucketSummary? {
        val afterIndex = buckets.indexOfFirst { it.timeBucket == bucketKey }
        return if (afterIndex < 0) null else buckets.getOrNull(afterIndex + 1)
    }

    fun nextOlderUnloadedBucket(fromDayKey: String? = null): TimeBucketSummary? {
        val loaded = loadedAssets.keys
        if (fromDayKey != null) {
            val fromIndex = indexOfDayBucket(buckets, fromDayKey)
            return if (fromIndex < 0 || fromIndex >= buckets.lastIndex) {
                null
            } else {
                buckets.drop(fromIndex + 1).firstOrNull { it.timeBucket !in loaded }
            }
        }
        val anchor = if (loaded.isEmpty()) -1 else buckets.indexOfLast { it.timeBucket in loaded }
        val candidates = if (anchor < 0) buckets else buckets.drop(anchor + 1)
        return candidates.firstOrNull { it.timeBucket !in loaded }
    }

    fun nextNewerUnloadedBucket(fromDayKey: String): TimeBucketSummary? {
        val fromIndex = indexOfDayBucket(buckets, fromDayKey)
        if (fromIndex <= 0) return null
        val loaded = loadedAssets.keys
        return buckets.take(fromIndex).lastOrNull { it.timeBucket !in loaded }
    }

    fun hasUnloadedBucketBetween(fromDayKey: String, toDayKey: String): Boolean {
        val from = parseYearMonth(fromDayKey)
        val to = parseYearMonth(toDayKey)
        if (from == null || to == null || from == to) return false
        val lo = minOf(from, to)
        val hi = maxOf(from, to)
        val loaded = loadedAssets.keys
        return buckets.any { bucket ->
            val ym = parseYearMonth(bucket.timeBucket)
            ym != null && ym.isAfter(lo) && ym.isBefore(hi) && bucket.timeBucket !in loaded
        }
    }

    fun assetsAroundBucket(bucketKey: String): List<TimelineAsset> {
        val index = buckets.indexOfFirst { it.timeBucket == bucketKey }
        if (index < 0) return loadedAssets[bucketKey].orEmpty()
        val current = loadedAssets[bucketKey].orEmpty()
        val prevKey = buckets.getOrNull(index - 1)?.timeBucket
        val nextKey = if (current.size < NEIGHBOR_BUCKET_MIN_ASSETS) {
            buckets.getOrNull(index + 1)?.timeBucket
        } else {
            null
        }
        return (loadedAssets[prevKey].orEmpty() + current + loadedAssets[nextKey].orEmpty())
            .distinctBy { it.id }
            .sortedByDescending { it.fileCreatedAt }
    }

    fun newestDayKeyForBucket(timeBucket: String): String? =
        loadedAssets[timeBucket].orEmpty()
            .takeIf { it.isNotEmpty() }
            ?.maxOf { it.localCaptureDate() }
            ?.toString()

    fun neighborKeysFor(monthOrDayKey: String): List<String> {
        val normalized = runCatching { monthBucketKey(LocalDate.parse(monthOrDayKey.take(DATE_PREFIX_LEN))) }
            .getOrElse { monthOrDayKey }
        val resolved = resolveBucketKey(normalized) ?: return listOf(normalized)
        val index = buckets.indexOfFirst { it.timeBucket == resolved }
        return listOfNotNull(
            resolved,
            buckets.getOrNull(index - 1)?.timeBucket,
            buckets.getOrNull(index + 1)?.timeBucket,
        ).distinct()
    }
}

private fun indexOfDayBucket(buckets: List<TimeBucketSummary>, dayKey: String): Int {
    val parsed = runCatching { LocalDate.parse(dayKey.take(DATE_PREFIX_LEN)) }.getOrNull() ?: return -1
    val target = YearMonth.from(parsed)
    return buckets.indexOfFirst { parseYearMonth(it.timeBucket) == target }
}

internal fun monthBucketKey(date: LocalDate): String =
    YearMonth.from(date).atDay(1).toString()

internal fun parseYearMonth(token: String): YearMonth? =
    runCatching { YearMonth.from(LocalDate.parse(token.take(DATE_PREFIX_LEN))) }.getOrElse {
        runCatching { YearMonth.parse(token.take(MONTH_PREFIX_LEN)) }.getOrNull()
    }
