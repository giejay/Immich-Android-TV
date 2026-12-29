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
import java.util.UUID

/**
 * Loads a person's photos through the timeline API, like Immich's own web UI.
 *
 * `/search` would miss photos that are only reachable through a shared album, and those of partners
 * who are not shown in the timeline.
 *
 * Stateless on purpose: a "page" is a run of whole month buckets worth about `pageCount` assets,
 * derived from the bucket list on every call, so paging needs no cache between requests. A random
 * order and the filters load every bucket as one page: they are applied here, so smaller pages would
 * stay grouped by month, or could be empty and end paging early.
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
            val everything = contentType != ContentType.ALL || favoritesOnly || order == PhotosOrder.RANDOM
            val pages = if (everything) listOf(allBuckets) else groupBucketsIntoPages(allBuckets, pageCount)
            val bucketsOfPage = pages.getOrNull(page - 1)
                ?: return@flatMap Either.Right(PersonAssetPage(emptyList(), hasMore = false))
            loadBuckets(personId, bucketsOfPage, apiOrder, favoritesOnly).map { assets ->
                val visible = assets
                    .filter { contentType == ContentType.ALL || it.type.equals(contentType.name, ignoreCase = true) }
                    // From shared albums the server also returns what the owner marked as favorite, but
                    // it only sets isFavorite on photos of the signed-in user.
                    .filter { !favoritesOnly || it.isFavorite }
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
