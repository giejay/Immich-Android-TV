package nl.giejay.android.tv.immich.people

import arrow.core.Either
import arrow.core.flatMap
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.timeline.toPartialAsset
import java.util.UUID

/**
 * Loads a person's photos through the timeline API instead of `/search`.
 *
 * `/search` only covers photos the user owns or a partner shares, so a person that was shared with a
 * dedicated TV account (whose photos are only reachable through a shared album) comes back empty.
 * The timeline with a `personId` is what Immich's own web UI uses and does cover them.
 *
 * Stateless on purpose: a "page" is a run of whole month buckets worth about `pageCount` assets,
 * derived from the bucket list on every call, so paging needs no cache between requests. The
 * timeline has no type filter, so a run made up only of the filtered-out type yields an empty page.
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
        return client.getPersonTimelineBuckets(personId, apiOrder, favoritesOnly).flatMap { buckets ->
            val pages = groupBucketsIntoPages(buckets, pageCount)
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

    private suspend fun loadBuckets(
        personId: UUID,
        buckets: List<TimeBucketSummary>,
        apiOrder: String,
        favoritesOnly: Boolean,
    ): Either<String, List<Asset>> {
        val assets = mutableListOf<Asset>()
        for (bucket in buckets) {
            when (val result = client.getPersonTimelineBucket(personId, bucket.timeBucket, apiOrder, favoritesOnly)) {
                is Either.Left -> return Either.Left(result.value)
                is Either.Right -> result.value.mapTo(assets) { it.toPartialAsset() }
            }
        }
        return Either.Right(assets)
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
