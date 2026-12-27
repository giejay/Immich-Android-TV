package nl.giejay.android.tv.immich.assets.feed

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PHOTO_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.RECENT_ASSETS_MONTHS_BACK
import nl.giejay.android.tv.immich.shared.prefs.SIMILAR_ASSETS_PERIOD_DAYS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class AssetFeedsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private fun asset(id: String, day: Int): Asset = Asset(
        id = id,
        type = "IMAGE",
        fileCreatedAt = Date.from(
            LocalDate.of(2024, 5, day).atStartOfDay(ZoneOffset.UTC).toInstant(),
        ),
    )

    private fun preferences() = FakeAppPreferences(
        mapOf(HOST_NAME.key() to "https://photos.example.com"),
    )

    private fun TestScope.collectFeed(
        viewModel: AssetFeedsViewModel,
        source: AssetFeedSource,
    ): StateFlow<AssetFeedUiState> {
        val state = viewModel.stateFor(source)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.collect() }
        return state
    }

    private fun AssetFeedUiState.assetIds(): List<String> =
        dayGroups.flatMap { group -> group.items }.map { it.id }

    @Test
    fun photosFeedLoadsTheFirstPageAndGroupsAssetsByDay() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(
                AssetFeedPage(
                    assets = listOf(asset("a", 1), asset("b", 1), asset("c", 2)),
                    hasMore = true,
                ),
            )
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())

        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)

        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.errorMessage).isNull()
        assertThat(state.value.hasMore).isTrue()
        assertThat(state.value.dayGroups.map { it.items.size }).containsExactly(2, 1).inOrder()
        assertThat(repo.queries.single().source).isEqualTo(AssetFeedSource.PHOTOS)
        assertThat(repo.queries.single().page).isEqualTo(1)
    }

    @Test
    fun feedsOtherThanPhotosCollapseIntoOneGridGroup() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a", 1), asset("b", 2)), false))
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())

        val state = collectFeed(viewModel, AssetFeedSource.RANDOM)

        assertThat(state.value.dayGroups).hasSize(1)
        assertThat(state.value.assetIds()).containsExactly("a", "b").inOrder()
    }

    @Test
    fun filterChangeKeepsTheGridMountedWhileTheNewPageLoads() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("old", 1)), false))
        }
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)
        assertThat(state.value.assetIds()).containsExactly("old")

        val gate = CompletableDeferred<Unit>()
        repo.gate = gate
        repo.enqueue(AssetFeedPage(listOf(asset("new", 2)), false))
        prefs.save(FILTER_CONTENT_TYPE, ContentType.IMAGE)

        // Replacing the grid with a loading state would drop D-pad focus off the filter chip.
        assertThat(state.value.isLoading).isTrue()
        assertThat(state.value.assetIds()).containsExactly("old")

        gate.complete(Unit)
        advanceUntilIdle()

        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.assetIds()).containsExactly("new")
        assertThat(repo.queries.map { it.contentType })
            .containsExactly(ContentType.ALL, ContentType.IMAGE).inOrder()
    }

    @Test
    fun loadMoreAppendsTheNextPageAndAFailedPageStopsPaging() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a", 1)), hasMore = true))
            enqueue(AssetFeedPage(listOf(asset("b", 2)), hasMore = true))
            enqueueError("Network down")
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.LoadMore)
        assertThat(state.value.assetIds()).containsExactly("a", "b").inOrder()
        assertThat(state.value.hasMore).isTrue()

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.LoadMore)
        assertThat(state.value.assetIds()).containsExactly("a", "b").inOrder()
        assertThat(state.value.isLoadingMore).isFalse()
        // The grid would otherwise retry the same broken page forever.
        assertThat(state.value.hasMore).isFalse()

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.LoadMore)
        assertThat(repo.queries).hasSize(3)
    }

    @Test
    fun aPageWithoutNewAssetsEndsPaging() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a", 1)), hasMore = true))
            enqueue(AssetFeedPage(listOf(asset("a", 1)), hasMore = true))
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.LoadMore)

        assertThat(state.value.assetIds()).containsExactly("a")
        assertThat(state.value.hasMore).isFalse()
    }

    @Test
    fun firstPageErrorClearsTheGridAndRefreshRecovers() = runTest {
        val repo = FakeAssetFeedRepository().apply { enqueueError("Server said no") }
        val viewModel = AssetFeedsViewModel(repo, preferences())
        val state = collectFeed(viewModel, AssetFeedSource.SEASONAL)

        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.errorMessage).isEqualTo("Server said no")
        assertThat(state.value.assetIds()).isEmpty()

        repo.enqueue(AssetFeedPage(listOf(asset("back", 3)), false))
        viewModel.onAction(AssetFeedSource.SEASONAL, AssetFeedAction.Refresh)

        assertThat(state.value.errorMessage).isNull()
        assertThat(state.value.assetIds()).containsExactly("back")
    }

    @Test
    fun theRecentWindowPrefReloadsOnlyTheRecentFeed() = runTest {
        val repo = FakeAssetFeedRepository()
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        collectFeed(viewModel, AssetFeedSource.PHOTOS)
        collectFeed(viewModel, AssetFeedSource.RECENT)
        assertThat(repo.queries.map { it.source })
            .containsExactly(AssetFeedSource.PHOTOS, AssetFeedSource.RECENT).inOrder()

        prefs.save(RECENT_ASSETS_MONTHS_BACK, 3)
        advanceUntilIdle()

        assertThat(repo.queries.map { it.source })
            .containsExactly(AssetFeedSource.PHOTOS, AssetFeedSource.RECENT, AssetFeedSource.RECENT).inOrder()
        assertThat(repo.queries.last().monthsBack).isEqualTo(3)
    }

    @Test
    fun theSeasonalWindowPrefReloadsOnlyTheSeasonalFeed() = runTest {
        val repo = FakeAssetFeedRepository()
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        collectFeed(viewModel, AssetFeedSource.PHOTOS)
        collectFeed(viewModel, AssetFeedSource.SEASONAL)

        prefs.save(SIMILAR_ASSETS_PERIOD_DAYS, 20)
        advanceUntilIdle()

        assertThat(repo.queries.map { it.source })
            .containsExactly(AssetFeedSource.PHOTOS, AssetFeedSource.SEASONAL, AssetFeedSource.SEASONAL).inOrder()
        assertThat(repo.queries.last().periodDays).isEqualTo(20)
    }

    @Test
    fun theLayoutPrefReshapesTheGridWithoutRefetching() = runTest {
        val prefs = preferences()
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a", 1)), hasMore = false))
        }
        val viewModel = AssetFeedsViewModel(repo, prefs)
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)
        assertThat(state.value.photoLayout).isEqualTo(PhotoLayout.ORIGINAL)

        prefs.save(PHOTO_LAYOUT, PhotoLayout.SQUARE)

        assertThat(state.value.photoLayout).isEqualTo(PhotoLayout.SQUARE)
        assertThat(repo.queries).hasSize(1)
    }

    @Test
    fun theEditedPhotoPrefRepaintsThumbnailsWithoutRefetching() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a", 1)), false))
        }
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)
        val before = state.value.dayGroups.single().items.single().thumbnailUrl!!

        prefs.save(SLIDER_LOAD_EDITED_PHOTO, true)
        advanceUntilIdle()

        assertThat(state.value.dayGroups.single().items.single().thumbnailUrl)
            .isEqualTo(before.replace("edited=false", "edited=true"))
        assertThat(repo.queries).hasSize(1)
    }

    @Test
    fun aPageThatLandsAfterAResetIsDiscarded() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("old", 1)), hasMore = true))
            enqueue(AssetFeedPage(listOf(asset("reloaded", 2)), hasMore = false))
        }
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)
        assertThat(state.value.assetIds()).containsExactly("old")

        // The slideshow asks for page two and is held there, so a chip reload can overtake it.
        val stalePage = CompletableDeferred<Unit>()
        repo.gateCall(2, stalePage)
        repo.fallback = Either.Right(AssetFeedPage(listOf(asset("stale", 3)), hasMore = true))
        var sliderResult: Pair<List<Asset>, Boolean>? = null
        val slider = launch { sliderResult = viewModel.loadMoreAssetsForSlider(AssetFeedSource.PHOTOS) }
        advanceUntilIdle()
        assertThat(repo.queries.map { it.page }).containsExactly(1, 2)

        prefs.save(FILTER_CONTENT_TYPE, ContentType.IMAGE)
        advanceUntilIdle()
        assertThat(state.value.assetIds()).containsExactly("reloaded")

        stalePage.complete(Unit)
        slider.join()

        assertThat(state.value.assetIds()).containsExactly("reloaded")
        assertThat(sliderResult).isEqualTo(emptyList<Asset>() to false)
    }

    @Test
    fun aResetCancelsTheFirstPageThatLoadMoreWasQueuedBehind() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("kept", 2)), hasMore = false))
        }
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(repo, prefs)
        val firstPage = CompletableDeferred<Unit>()
        repo.gateCall(1, firstPage)
        val state = collectFeed(viewModel, AssetFeedSource.PHOTOS)

        // A prefetch is queued while the first page is still in flight; it must not take over the
        // reset's ability to cancel the page that the reset replaces.
        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.LoadMore)
        advanceUntilIdle()

        prefs.save(FILTER_CONTENT_TYPE, ContentType.IMAGE)
        advanceUntilIdle()
        assertThat(state.value.assetIds()).containsExactly("kept")

        // Completing the abandoned request must not overwrite the reloaded feed.
        firstPage.complete(Unit)
        advanceUntilIdle()

        assertThat(state.value.assetIds()).containsExactly("kept")
    }
}
