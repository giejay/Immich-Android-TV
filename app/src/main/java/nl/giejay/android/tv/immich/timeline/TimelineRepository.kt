package nl.giejay.android.tv.immich.timeline

import arrow.core.Either
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset

/** Source of timeline buckets, per-month assets, and on-this-day memories. */
interface TimelineRepository {
    suspend fun loadBuckets(
        userId: String?,
        showPartnerPhotos: Boolean,
    ): Either<String, List<TimeBucketSummary>>

    suspend fun loadBucketAssets(
        timeBucket: String,
        userId: String?,
        showPartnerPhotos: Boolean,
    ): Either<String, List<TimelineAsset>>

    suspend fun loadMemories(): Either<String, List<Memory>>
}
