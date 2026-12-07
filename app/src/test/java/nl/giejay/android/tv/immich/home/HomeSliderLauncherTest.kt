package nl.giejay.android.tv.immich.home

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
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
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val mode = android.content.Context.MODE_PRIVATE
        context.getSharedPreferences("nl.giejay.android.tv.immich_preferences", mode).edit().clear().commit()
        PreferenceManager.init(context)
        sliderViewModel = MediaSliderViewModel()
        preferences = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        launcher = HomeSliderLauncher(sliderViewModel, preferences)
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val mode = android.content.Context.MODE_PRIVATE
        context.getSharedPreferences("nl.giejay.android.tv.immich_preferences", mode).edit().clear().commit()
        PreferenceManager.init(context)
    }

    private fun testAsset(id: String): Asset = Asset(
        id = id,
        type = "IMAGE",
        fileCreatedAt = Date(1_000),
        deviceAssetId = "$id.jpg",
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
