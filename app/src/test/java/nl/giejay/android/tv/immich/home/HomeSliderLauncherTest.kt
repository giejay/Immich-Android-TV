package nl.giejay.android.tv.immich.home

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_MERGE_PORTRAIT_PHOTOS
import nl.giejay.mediaslider.viewmodel.MediaSliderViewModel
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class HomeSliderLauncherTest {

    private lateinit var sliderViewModel: MediaSliderViewModel
    private lateinit var preferences: FakeAppPreferences
    private lateinit var launcher: HomeSliderLauncher

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        PreferenceManager.init(context)
        sliderViewModel = MediaSliderViewModel()
        preferences = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to "https://photos.example.com",
                API_KEY.key() to "secret-api-key",
            ),
        )
        launcher = HomeSliderLauncher(sliderViewModel, preferences)
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        PreferenceManager.init(context)
    }

    private fun testAsset(
        id: String,
        type: String = "IMAGE",
        orientation: Int? = null,
    ): Asset = Asset(
        id = id,
        type = type,
        fileCreatedAt = Date(1_000),
        deviceAssetId = "$id.jpg",
        exifInfo = orientation?.let { AssetExifInfo(orientation = it) },
    )

    @Test
    fun launchSmallListLoadsAllItemsAndNavigates() {
        var navigated = false
        val assets = (1..10).map { testAsset("a-$it") }

        launcher.launch(assets = assets, navigate = { navigated = true })

        assertThat(navigated).isTrue()
        val config = sliderViewModel.configuration!!
        assertThat(config.items).hasSize(10)
        assertThat(config.loadMore).isNull()
    }

    @Test
    fun launchMemoriesLoadsAllItemsSoTheProgressBarKnowsTheTotal() {
        launcher.launch(assets = (1..150).map { testAsset("a-$it") }, navigate = {}, timelineView = true)

        val config = sliderViewModel.configuration!!
        assertThat(config.items).hasSize(150)
        assertThat(config.loadMore).isNull()
    }

    @Test
    fun launchVideoUsesApiKeyFromAppPreferences() {
        val assets = listOf(testAsset("vid-1", type = "VIDEO"))

        launcher.launch(assets = assets, navigate = {})

        val item = sliderViewModel.configuration!!.items.single().mainItem
        assertThat(item.url)
            .isEqualTo("https://photos.example.com/api/assets/vid-1/video/playback?apiKey=secret-api-key")
    }

    @Test
    fun launchLargeListBatchingWindowsInitialItemsAndPagingFetchesNextChunks() = runTest {
        var navigated = false
        val assets = (1..250).map { testAsset("a-$it") }

        launcher.launch(
            assets = assets,
            startAssetId = "a-1",
            navigate = { navigated = true },
        )

        assertThat(navigated).isTrue()
        val config = sliderViewModel.configuration!!
        assertThat(config.items).hasSize(100)

        val loadMore = config.loadMore
        assertThat(loadMore).isNotNull()

        val firstMore = loadMore!!()
        assertThat(firstMore.canLoadMore).isTrue()
        assertThat(firstMore.items).hasSize(100)

        val secondMore = loadMore()
        assertThat(secondMore.canLoadMore).isFalse()
        assertThat(secondMore.items).hasSize(50)
    }

    @Test
    fun windowedPagingAlignsPortraitPairsAcrossChunkBoundary() = runTest {
        preferences.save(SLIDER_MERGE_PORTRAIT_PHOTOS, true)
        val assets = (1..120).map { index ->
            // Indices 99 (a-100) and 100 (a-101) are adjacent portraits spanning the 100-item boundary.
            val orientation = if (index == 100 || index == 101) 6 else 1
            testAsset("a-$index", orientation = orientation)
        }

        launcher.launch(assets = assets, startAssetId = "a-1", navigate = {})

        val config = sliderViewModel.configuration!!
        assertThat(config.items).hasSize(100)
        val lastInitial = config.items.last()
        assertThat(lastInitial.ids()).containsExactly("a-100", "a-101").inOrder()

        val nextChunk = config.loadMore!!()
        assertThat(nextChunk.items.first().ids()).containsExactly("a-102")
        assertThat(nextChunk.items).hasSize(19)
        assertThat(nextChunk.canLoadMore).isFalse()
    }

    @Test
    fun windowedPagingDelegatesToLoadMoreAssetsWhenInMemoryAssetsExhausted() = runTest {
        val inMemoryAssets = (1..150).map { testAsset("a-$it") }
        val networkAssets = (151..200).map { testAsset("a-$it") }
        var networkCalls = 0

        launcher.launch(
            assets = inMemoryAssets,
            startAssetId = "a-1",
            navigate = {},
            loadMoreAssets = {
                networkCalls++
                networkAssets to false
            },
        )

        val loadMore = sliderViewModel.configuration!!.loadMore!!
        val inMemoryMore = loadMore()
        assertThat(inMemoryMore.canLoadMore).isTrue()
        assertThat(inMemoryMore.items).hasSize(50)
        assertThat(networkCalls).isEqualTo(0)

        val networkMore = loadMore()
        assertThat(networkMore.canLoadMore).isFalse()
        assertThat(networkMore.items).hasSize(50)
        assertThat(networkCalls).isEqualTo(1)
    }
}
