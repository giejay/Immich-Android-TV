package nl.giejay.android.tv.immich.timeline

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.MemoryData
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.SHOW_PARTNER_PHOTOS_IN_TIMELINE
import org.junit.Rule
import org.junit.Test
import java.time.OffsetDateTime
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class TimelineViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val coroutinesRule = CoroutinesTestRule(testDispatcher)

    private fun prefs(showPartners: Boolean = true) = FakeAppPreferences(
        mapOf(
            HOST_NAME.key() to "https://immich.example.com",
            API_KEY.key() to "secret",
            SHOW_PARTNER_PHOTOS_IN_TIMELINE.key() to showPartners,
        ),
    )

    private fun viewModel(repo: TimelineRepository, showPartners: Boolean = true) =
        TimelineViewModel(repo, prefs(showPartners)).apply {
            ioDispatcher = testDispatcher
            computeDispatcher = testDispatcher
            prefetchDebounceMs = 0L
        }

    private fun asset(id: String, createdAt: String = "2026-07-01T12:00:00Z") = TimelineAsset(
        id = id,
        ratio = 1.5,
        isFavorite = false,
        isImage = true,
        thumbhash = null,
        fileCreatedAt = OffsetDateTime.parse(createdAt),
        localOffsetHours = 0.0,
        duration = null,
    )

    @Test
    fun initializesEagerMonthsAndBuildsLayoutWithMemories() = runTest {
        val bucketCalls = AtomicInteger(0)
        val repo = FakeTimelineRepository(
            buckets = { _, _ ->
                Either.Right(
                    listOf(
                        TimeBucketSummary("2026-07-01", 2),
                        TimeBucketSummary("2026-06-01", 1),
                        TimeBucketSummary("2026-05-01", 1),
                        TimeBucketSummary("2026-04-01", 1),
                    ),
                )
            },
            bucketAssets = { bucket, _, _ ->
                bucketCalls.incrementAndGet()
                Either.Right(listOf(asset("$bucket-a", "${bucket.take(7)}-10T12:00:00Z")))
            },
            memories = {
                Either.Right(
                    listOf(
                        Memory(
                            id = "m1",
                            type = "on_this_day",
                            memoryAt = Date(),
                            data = MemoryData(2023),
                            assets = listOf(Asset(id = "mem-1", type = "IMAGE")),
                        ),
                    ),
                )
            },
        )
        val vm = viewModel(repo)

        vm.initialize()
        vm.onAction(TimelineAction.SetViewport(1000, 200, 10, "Today", "Yesterday"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(bucketCalls.get()).isEqualTo(3)
        assertThat(state.items.first()).isInstanceOf(TimelineMosaicItem.MemoriesRow::class.java)
        assertThat(state.days).hasSize(3)
        assertThat(vm.memoryById("m1")?.id).isEqualTo("m1")
    }

    @Test
    fun partnerTimelineOmitsMemoriesAndToleratesEmptyState() = runTest {
        val memoryCalls = AtomicInteger(0)
        val capturedPartnerId = mutableListOf<String?>()
        val repo = FakeTimelineRepository(
            buckets = { userId, _ ->
                capturedPartnerId += userId
                Either.Right(listOf(TimeBucketSummary("2026-07-01", 1)))
            },
            bucketAssets = { _, _, _ -> Either.Right(listOf(asset("p1"))) },
            memories = {
                memoryCalls.incrementAndGet()
                Either.Right(emptyList())
            },
        )
        val vm = viewModel(repo)

        vm.initialize(partnerId = "partner-7", partnerName = "Alice")
        vm.onAction(TimelineAction.SetViewport(1000, 200, 10, "Today", "Yesterday"))
        advanceUntilIdle()

        assertThat(memoryCalls.get()).isEqualTo(0)
        assertThat(capturedPartnerId).containsExactly("partner-7")
        assertThat(vm.uiState.value.partnerName).isEqualTo("Alice")
        assertThat(vm.uiState.value.items.filterIsInstance<TimelineMosaicItem.MemoriesRow>()).isEmpty()
    }

    @Test
    fun togglingPartnerPreferenceReloadsTimelineFromScratch() = runTest {
        val preferences = prefs(showPartners = true)
        val bucketFlags = mutableListOf<Boolean>()
        val repo = FakeTimelineRepository(
            buckets = { _, showPartner ->
                bucketFlags += showPartner
                Either.Right(listOf(TimeBucketSummary("2026-07-01", 1)))
            },
            bucketAssets = { _, _, _ -> Either.Right(listOf(asset("a1"))) },
        )
        val vm = TimelineViewModel(repo, preferences).apply {
            ioDispatcher = testDispatcher
            computeDispatcher = testDispatcher
            prefetchDebounceMs = 0L
        }
        vm.initialize()
        advanceUntilIdle()

        preferences.save(SHOW_PARTNER_PHOTOS_IN_TIMELINE, false)
        advanceUntilIdle()

        assertThat(bucketFlags).containsExactly(true, false).inOrder()
    }

    @Test
    fun jumpToMonthLoadsTargetAndEmitsFocusRequest() = runTest {
        val repo = FakeTimelineRepository(
            buckets = { _, _ ->
                Either.Right(
                    listOf(
                        TimeBucketSummary("2026-07-01", 1),
                        TimeBucketSummary("2026-06-01", 1),
                        TimeBucketSummary("2026-05-01", 1),
                        TimeBucketSummary("2024-02-01", 1),
                    ),
                )
            },
            bucketAssets = { bucket, _, _ ->
                Either.Right(listOf(asset("$bucket-1", "${bucket.take(7)}-08T12:00:00Z")))
            },
        )
        val vm = viewModel(repo)
        vm.initialize()
        vm.onAction(TimelineAction.SetViewport(1000, 200, 10, "Today", "Yesterday"))
        advanceUntilIdle()

        vm.onAction(TimelineAction.FocusAsset("2026-07-01-1", "2026-07-08"))
        vm.onAction(TimelineAction.JumpToMonth("2024-02-01", focusMosaic = true))
        advanceUntilIdle()

        val focusTarget = vm.uiState.value.focusRequest?.target as? TimelineFocusTarget.Month
        assertThat(focusTarget).isNotNull()
        assertThat(focusTarget?.monthKey).isEqualTo("2024-02-01")
        assertThat(focusTarget?.dayKey).isEqualTo("2024-02-08")
        assertThat(focusTarget?.focusMosaic).isTrue()
        assertThat(vm.uiState.value.lastFocusedAssetId).isNull()
        assertThat(vm.uiState.value.lastFocusedMemoryId).isNull()
    }

    @Test
    fun refreshCancelsStaleInFlightBucketAndIgnoresLateResponse() = runTest {
        var generation = 0
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val repo = FakeTimelineRepository(
            buckets = { _, _ ->
                generation++
                val tag = if (generation == 1) "old" else "new"
                Either.Right(listOf(TimeBucketSummary("$tag-bucket", 1)))
            },
            bucketAssets = { bucket, _, _ ->
                if (bucket == "old-bucket") {
                    gate.await()
                    Either.Right(listOf(asset("stale-asset", "2025-01-01T10:00:00Z")))
                } else {
                    Either.Right(listOf(asset("fresh-asset", "2026-07-01T10:00:00Z")))
                }
            },
        )
        val vm = viewModel(repo)
        vm.initialize()
        vm.onAction(TimelineAction.SetViewport(1000, 200, 10, "Today", "Yesterday"))
        advanceUntilIdle()

        vm.onAction(TimelineAction.Refresh)
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        assertThat(vm.uiState.value.days.flatMap { it.assets }.map { it.id })
            .containsExactly("fresh-asset")
    }

    @Test
    fun sliderSeedLoadsFurtherBucketsWithoutDuplicatesAndRestoresFocus() = runTest {
        val repo = FakeTimelineRepository(
            buckets = { _, _ ->
                Either.Right(
                    listOf(
                        TimeBucketSummary("2026-07-01", 1),
                        TimeBucketSummary("2026-06-01", 1),
                        TimeBucketSummary("2026-05-01", 1),
                        TimeBucketSummary("2026-04-01", 1),
                    ),
                )
            },
            bucketAssets = { bucket, _, _ ->
                when (bucket) {
                    "2026-04-01" -> Either.Right(listOf(asset("2026-05-asset"), asset("apr-asset")))
                    else -> Either.Right(listOf(asset("${bucket.take(7)}-asset", "${bucket.take(7)}-05T12:00:00Z")))
                }
            },
        )
        val vm = viewModel(repo)
        vm.initialize()
        advanceUntilIdle()

        val seed = vm.sliderSeedForAsset("2026-07-asset")!!
        val (firstMore, firstHasMore) = seed.loadMore()
        val (secondMore, secondHasMore) = seed.loadMore()
        advanceUntilIdle()

        assertThat(seed.startAssetId).isEqualTo("2026-07-asset")
        assertThat(firstMore.map { it.id }).containsExactly("2026-05-asset")
        assertThat(firstHasMore).isTrue()
        assertThat(secondMore.map { it.id }).containsExactly("apr-asset")
        assertThat(secondHasMore).isFalse()

        vm.onReturnFromSlider(assetId = "apr-asset")
        assertThat(vm.uiState.value.lastFocusedAssetId).isEqualTo("apr-asset")
        assertThat(vm.uiState.value.focusRequest?.target).isEqualTo(
            TimelineFocusTarget.Asset("apr-asset"),
        )
    }

    private class FakeTimelineRepository(
        private val buckets: suspend (String?, Boolean) -> Either<String, List<TimeBucketSummary>>,
        private val bucketAssets: suspend (String, String?, Boolean) -> Either<String, List<TimelineAsset>>,
        private val memories: suspend () -> Either<String, List<Memory>> = { Either.Right(emptyList()) },
    ) : TimelineRepository {
        override suspend fun loadBuckets(userId: String?, showPartnerPhotos: Boolean) =
            buckets(userId, showPartnerPhotos)

        override suspend fun loadBucketAssets(timeBucket: String, userId: String?, showPartnerPhotos: Boolean) =
            bucketAssets(timeBucket, userId, showPartnerPhotos)

        override suspend fun loadMemories() = memories()
    }
}
