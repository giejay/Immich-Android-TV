package nl.giejay.android.tv.immich.timeline

import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime

class TimelineBucketStoreTest {

    private fun asset(
        id: String,
        createdAt: String = "2026-07-01T12:00:00Z",
        localOffsetHours: Double = 0.0,
    ) = TimelineAsset(
        id = id,
        ratio = 1.0,
        isFavorite = false,
        isImage = true,
        thumbhash = null,
        fileCreatedAt = OffsetDateTime.parse(createdAt),
        localOffsetHours = localOffsetHours,
        duration = null,
    )

    @Test
    fun resolveBucketKeyAndBucketKeyForAssetMatchAcrossFormats() {
        val store = TimelineBucketStore(
            buckets = listOf(TimeBucketSummary("2022-01-01T00:00:00.000Z", 1)),
            loadedAssets = mapOf("2022-01-01T00:00:00.000Z" to listOf(asset("x", "2022-01-15T12:00:00Z"))),
        )

        assertThat(store.bucketKeyForAsset("x")).isEqualTo("2022-01-01T00:00:00.000Z")
        assertThat(store.resolveBucketKey("2022-01")).isEqualTo("2022-01-01T00:00:00.000Z")
        assertThat(store.resolveBucketKey("2022-01-15")).isEqualTo("2022-01-01T00:00:00.000Z")
        assertThat(monthBucketKey(LocalDate.of(2026, 7, 13))).isEqualTo("2026-07-01")
    }

    @Test
    fun nextOlderAndNewerUnloadedBucketsBridgeAroundLoadedIslands() {
        val store = TimelineBucketStore(
            buckets = listOf(
                TimeBucketSummary("2026-07-01", 1),
                TimeBucketSummary("2026-06-01", 1),
                TimeBucketSummary("2026-05-01", 1),
                TimeBucketSummary("2026-04-01", 1),
            ),
            loadedAssets = mapOf(
                "2026-07-01" to listOf(asset("a")),
                "2026-04-01" to listOf(asset("b", "2026-04-10T10:00:00Z")),
            ),
        )

        assertThat(store.hasUnloadedBucketBetween("2026-07-01", "2026-04-10")).isTrue()
        assertThat(store.hasUnloadedBucketBetween("2026-07-01", "2026-07-15")).isFalse()
        assertThat(store.nextNewerUnloadedBucket("2026-04-10")?.timeBucket).isEqualTo("2026-05-01")
        assertThat(store.nextOlderUnloadedBucket("2026-07-01")?.timeBucket).isEqualTo("2026-06-01")
        assertThat(store.nextOlderUnloadedBucket()).isNull()
        assertThat(store.nextBucketAfter("2026-07-01")?.timeBucket).isEqualTo("2026-06-01")
    }

    @Test
    fun assetsAroundBucketIncludesNeighborBucketsWhenSmall() {
        val store = TimelineBucketStore(
            buckets = listOf(
                TimeBucketSummary("2026-07-01", 1),
                TimeBucketSummary("2026-06-01", 1),
                TimeBucketSummary("2026-05-01", 1),
            ),
            loadedAssets = mapOf(
                "2026-07-01" to listOf(asset("jul", "2026-07-02T12:00:00Z")),
                "2026-06-01" to listOf(asset("jun", "2026-06-02T12:00:00Z")),
                "2026-05-01" to listOf(asset("may", "2026-05-02T12:00:00Z")),
            ),
        )

        val around = store.assetsAroundBucket("2026-06-01").map { it.id }

        assertThat(around).containsExactly("jul", "jun", "may").inOrder()
    }

    @Test
    fun newestDayKeyForBucketUsesLocalCaptureDateNotUtcLabel() {
        val store = TimelineBucketStore(
            buckets = listOf(TimeBucketSummary("2022-01-01", 1)),
            loadedAssets = mapOf(
                "2022-01-01" to listOf(
                    asset(
                        id = "nye",
                        createdAt = "2022-01-01T05:00:00Z",
                        localOffsetHours = -8.0,
                    ),
                ),
            ),
        )

        assertThat(store.newestDayKeyForBucket("2022-01-01")).isEqualTo("2021-12-31")
    }
}
