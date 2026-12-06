package nl.giejay.android.tv.immich.assets.feed

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SHOW_FAVORITES_ONLY
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class AssetFeedActionsTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private fun asset(id: String): Asset = Asset(
        id = id,
        type = "IMAGE",
        fileCreatedAt = Date.from(
            LocalDate.of(2024, 5, 1).atStartOfDay(ZoneOffset.UTC).toInstant(),
        ),
    )

    private fun preferences() = FakeAppPreferences(
        mapOf(HOST_NAME.key() to "https://photos.example.com"),
    )

    @Test
    fun sortChipCyclesPhotosOnlyAndNeverStoresRandomOrder() = runTest {
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(FakeAssetFeedRepository(), prefs)

        viewModel.onAction(AssetFeedSource.RANDOM, AssetFeedAction.CycleSort)
        assertThat(prefs.get(ALL_ASSETS_SORTING)).isEqualTo(PhotosOrder.NEWEST_OLDEST)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.CycleSort)
        assertThat(prefs.get(ALL_ASSETS_SORTING)).isEqualTo(PhotosOrder.OLDEST_NEWEST)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.CycleSort)
        assertThat(prefs.get(ALL_ASSETS_SORTING)).isEqualTo(PhotosOrder.NEWEST_OLDEST)
    }

    @Test
    fun contentAndFavoritesChipsPersistTheirPreferences() = runTest {
        val prefs = preferences()
        val viewModel = AssetFeedsViewModel(FakeAssetFeedRepository(), prefs)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.CycleContentType)
        assertThat(prefs.get(FILTER_CONTENT_TYPE)).isEqualTo(ContentType.IMAGE)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.CycleContentType)
        assertThat(prefs.get(FILTER_CONTENT_TYPE)).isEqualTo(ContentType.VIDEO)

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.ToggleFavoritesOnly)
        assertThat(prefs.get(ALL_ASSETS_SHOW_FAVORITES_ONLY)).isTrue()

        viewModel.onAction(AssetFeedSource.PHOTOS, AssetFeedAction.ToggleFavoritesOnly)
        assertThat(prefs.get(ALL_ASSETS_SHOW_FAVORITES_ONLY)).isFalse()
    }

    @Test
    fun reshuffleReplacesTheRandomFeedFromPageOne() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("first")), false))
            enqueue(AssetFeedPage(listOf(asset("second")), false))
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())
        // Creating the feed starts its first page load.
        viewModel.stateFor(AssetFeedSource.RANDOM)

        assertThat(viewModel.currentAssets(AssetFeedSource.RANDOM).map { it.id })
            .containsExactly("first")

        viewModel.onAction(AssetFeedSource.RANDOM, AssetFeedAction.Reshuffle)

        assertThat(viewModel.currentAssets(AssetFeedSource.RANDOM).map { it.id })
            .containsExactly("second")
        assertThat(repo.queries.map { it.page }).containsExactly(1, 1).inOrder()
    }

    @Test
    fun sliderLoadMoreReturnsTheNextPageExactlyOnce() = runTest {
        val repo = FakeAssetFeedRepository().apply {
            enqueue(AssetFeedPage(listOf(asset("a"), asset("b")), hasMore = true))
            enqueue(AssetFeedPage(listOf(asset("c")), hasMore = false))
        }
        val viewModel = AssetFeedsViewModel(repo, preferences())
        // Creating the feed loads page one, which is the page the slideshow continues from.
        viewModel.stateFor(AssetFeedSource.PHOTOS)

        val (more, hasMore) = viewModel.loadMoreAssetsForSlider(AssetFeedSource.PHOTOS)

        assertThat(more.map { it.id }).containsExactly("c")
        assertThat(hasMore).isFalse()
        assertThat(repo.queries.last().page).isEqualTo(2)
        // The slideshow and the grid share one page counter, so the next ask has nothing left.
        assertThat(viewModel.loadMoreAssetsForSlider(AssetFeedSource.PHOTOS).first).isEmpty()
    }
}
