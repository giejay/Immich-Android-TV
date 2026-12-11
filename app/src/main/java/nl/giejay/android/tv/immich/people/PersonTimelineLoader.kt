package nl.giejay.android.tv.immich.people

import arrow.core.Either
import arrow.core.flatMap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.timeline.toPartialAsset
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

/**
 * Loads a person's photos through the timeline API instead of `/search`.
 *
 * `/search` only covers photos the user owns or a partner shares, so a person that was shared with a
 * dedicated TV account (whose photos are only reachable through a shared album) comes back empty.
 * The timeline with a `personId` is what Immich's own web UI uses and does cover them.
 *
 * Stateless on purpose: a "page" is a run of whole month buckets worth about `pageCount` assets,
 * derived from the bucket list on every call, so paging needs no cache between requests. The
 * timeline has no type filter and returns thin rows without tags, so two limits follow: a type
 * filter loads every bucket as one page (a filtered run could otherwise be empty and end paging
 * early), and the excluded-tag filter of `/search` cannot be applied.
 */
internal class PersonTimelineLoader(private val client: ApiClient) {

    suspend fun load(
        personId: UUID,
        page: Int,
        pageCount: Int,
        order: PhotosOrder,
        contentType: ContentType,
        favoritesOnly: Boolean,
    ): Either<String, PersonAssetPage> {
        val apiOrder = if (order == PhotosOrder.OLDEST_NEWEST) "asc" else "desc"
        return client.getPersonTimelineBuckets(personId, apiOrder, favoritesOnly).flatMap { allBuckets ->
            val everything = contentType != ContentType.ALL
            val buckets = if (order == PhotosOrder.RANDOM) allBuckets.shuffled(dailySeed(personId)) else allBuckets
            val pages = if (everything) listOf(buckets) else groupBucketsIntoPages(buckets, pageCount)
            val bucketsOfPage = pages.getOrNull(page - 1)
                ?: return@flatMap Either.Right(PersonAssetPage(emptyList(), hasMore = false))
            loadBuckets(personId, bucketsOfPage, apiOrder, favoritesOnly).map { assets ->
                val visible = assets.filter {
                    contentType == ContentType.ALL || it.type.equals(contentType.name, ignoreCase = true)
                }
                PersonAssetPage(
                    assets = if (order == PhotosOrder.RANDOM) visible.shuffled() else visible,
                    hasMore = page < pages.size,
                )
            }
        }
    }

    /** Fetches the buckets a few at a time, keeping their order, and stops at the first failure. */
    private suspend fun loadBuckets(
        personId: UUID,
        buckets: List<TimeBucketSummary>,
        apiOrder: String,
        favoritesOnly: Boolean,
    ): Either<String, List<Asset>> = coroutineScope {
        val permits = Semaphore(PARALLEL_BUCKET_REQUESTS)
        val results = buckets.map { bucket ->
            async {
                permits.withPermit {
                    client.getPersonTimelineBucket(personId, bucket.timeBucket, apiOrder, favoritesOnly)
                }
            }
        }.awaitAll()
        results.firstOrNull { it.isLeft() }?.let { return@coroutineScope Either.Left(it.leftOrNull().orEmpty()) }
        Either.Right(results.flatMap { result -> result.getOrNull().orEmpty().map { it.toPartialAsset() } })
    }

    private companion object {
        const val PARALLEL_BUCKET_REQUESTS = 4

        /**
         * "Random" has to give the same bucket order on every call of a session or the pages would
         * overlap, so the shuffle is seeded; it changes daily so each day starts somewhere new.
         */
        fun dailySeed(personId: UUID) = Random(personId.hashCode() + LocalDate.now().toEpochDay())
    }
}

/** Packs consecutive buckets into pages of at least [pageCount] assets (the last may be smaller). */
internal fun groupBucketsIntoPages(buckets: List<TimeBucketSummary>, pageCount: Int): List<List<TimeBucketSummary>> {
    val pages = mutableListOf<List<TimeBucketSummary>>()
    var current = mutableListOf<TimeBucketSummary>()
    var assetsInCurrent = 0
    for (bucket in buckets) {
        current.add(bucket)
        assetsInCurrent += bucket.count
        if (assetsInCurrent >= pageCount) {
            pages.add(current)
            current = mutableListOf()
            assetsInCurrent = 0
        }
    }
    if (current.isNotEmpty()) pages.add(current)
    return pages
}
