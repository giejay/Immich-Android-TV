package nl.giejay.android.tv.immich.album.details

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.album.AlbumAssetPage
import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PHOTOS_SORTING_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import org.junit.Rule
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumDetailsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakeAlbumRepository(
        var album: Album,
        var pages: Map<Int, AlbumAssetPage>,
        var randomAssets: List<Asset> = emptyList(),
        var allAssets: List<Asset> = randomAssets,
        var isOffline: Boolean = false,
    ) : AlbumRepository {
        val randomFavorites = mutableListOf<Boolean>()
        val loadedOrders = mutableListOf<PhotosOrder>()
        val loadedTypes = mutableListOf<ContentType>()
        val loadedFavorites = mutableListOf<Boolean>()

        /** While set, album pages wait for it, so a test can look at a reload in progress. */
        var pageGate: CompletableDeferred<Unit>? = null
        var pageError: String? = null

        override suspend fun loadAlbums(): Either<String, List<Album>> = Either.Right(listOf(album))
        override suspend fun loadAlbum(albumId: String): Either<String, Album> = Either.Right(album)
        override suspend fun loadAlbumAssets(
            albumId: String,
            albumName: String,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, AlbumAssetPage> {
            loadedOrders += order
            loadedTypes += contentType
            loadedFavorites += favoritesOnly
            pageGate?.await()
            pageError?.let { return Either.Left(it) }
            return Either.Right(pages[page] ?: AlbumAssetPage(emptyList(), false))
        }

        override suspend fun loadRandomAlbumAssets(
            albumId: String,
            albumName: String,
            pageCount: Int,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, List<Asset>> {
            randomFavorites += favoritesOnly
            return if (isOffline) Either.Left("offline") else Either.Right(randomAssets)
        }

        override suspend fun loadAllAlbumAssets(
            albumId: String,
            albumName: String,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, List<Asset>> = if (isOffline) Either.Left("offline") else Either.Right(allAssets)
    }

    private fun sampleAlbum(assetCount: Int = 3): Album = Album(
        id = "alb-1",
        albumName = "Hiking 2023",
        albumThumbnailAssetId = "a1",
        updatedAt = Date(1000),
        assetCount = assetCount,
    )

    @Test
    fun loadsAlbumAssetsPaginatesAndTogglesPerAlbumPrefsAndScreensaver() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val page1 = AlbumAssetPage(
            assets = listOf(
                Asset(id = "a1", type = "IMAGE", fileCreatedAt = Date(1_000_000)),
                Asset(id = "a2", type = "VIDEO", fileCreatedAt = Date(1_000_000)),
            ),
            hasMore = true,
        )
        val page2 = AlbumAssetPage(
            assets = listOf(Asset(id = "a3", type = "IMAGE", fileCreatedAt = Date(2_000_000))),
            hasMore = false,
        )
        val repo = FakeAlbumRepository(sampleAlbum(), mapOf(1 to page1, 2 to page2))
        val viewModel = AlbumDetailsViewModel(repo, prefs)
        viewModel.initialize("alb-1", "Hiking 2023")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val initial = viewModel.uiState.value
        assertThat(initial.isLoading).isFalse()
        assertThat(initial.itemCount).isEqualTo(AlbumItemCount.Items(3))
        assertThat(initial.hasMore).isTrue()
        assertThat(initial.isScreensaverAlbum).isFalse()

        viewModel.onAction(AlbumDetailsAction.LoadMore)
        assertThat(viewModel.uiState.value.totalLoadedCount).isEqualTo(3)
        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 2, videos = 1))
        assertThat(viewModel.uiState.value.hasMore).isFalse()

        viewModel.onAction(AlbumDetailsAction.ToggleUseAsScreensaver)
        assertThat(viewModel.uiState.value.isScreensaverAlbum).isTrue()
        assertThat(prefs.get(SCREENSAVER_ALBUMS)).containsExactly("alb-1")

        viewModel.onAction(AlbumDetailsAction.SelectContentType(ContentType.IMAGE))
        assertThat(prefs.get(FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM("alb-1", "Hiking 2023")))
            .isEqualTo(ContentType.IMAGE)

        viewModel.onAction(AlbumDetailsAction.ToggleFavoritesOnly)
        assertThat(prefs.get(FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM("alb-1"))).isTrue()
        assertThat(repo.loadedFavorites.last()).isTrue()

        viewModel.onAction(AlbumDetailsAction.SelectSort(PhotosOrder.RANDOM))
        val savedSort = prefs.get(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM("alb-1", "Hiking 2023"))
        assertThat(savedSort).isEqualTo(PhotosOrder.RANDOM)
    }

    @Test
    fun showsTheAlbumTotalButLeavesTheLastDayOpenWhilePagesAreMissing() = runTest {
        val firstPage = photosOn("2026-10-23", 1..20) + photosOn("2026-10-24", 1..30)
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 60),
            pages = mapOf(
                1 to AlbumAssetPage(firstPage, hasMore = true),
                2 to AlbumAssetPage(photosOn("2026-10-24", 31..40), hasMore = false),
            ),
        )
        val viewModel = openAlbum(repo)

        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.Items(60))
        assertThat(viewModel.uiState.value.dayGroups.map { it.itemCount }).containsExactly(20, null).inOrder()

        viewModel.loadMoreAssetsForSlider()

        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.PhotosAndVideos(photos = 60, videos = 0))
        assertThat(viewModel.uiState.value.dayGroups.map { it.itemCount }).containsExactly(20, 40).inOrder()
    }

    @Test
    fun ignoresTheAlbumTotalWhileAFilterIsOn() = runTest {
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 200),
            pages = mapOf(1 to AlbumAssetPage(photosOn("2026-10-24", 1..50), hasMore = true)),
        )
        val viewModel = openAlbum(repo)

        viewModel.onAction(AlbumDetailsAction.ToggleFavoritesOnly)
        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.AtLeast(50))

        viewModel.onAction(AlbumDetailsAction.ToggleFavoritesOnly)
        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.Items(200))

        viewModel.onAction(AlbumDetailsAction.SelectContentType(ContentType.IMAGE))
        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.AtLeast(50))
    }

    @Test
    fun groupingByDayCanBeTurnedOffWithoutChangingTheOrderOrReloading() = runTest {
        val assets = photosOn("2026-10-23", 1..2) + photosOn("2026-10-24", 1..2)
        val repo = FakeAlbumRepository(sampleAlbum(assetCount = 4), mapOf(1 to AlbumAssetPage(assets, hasMore = false)))
        val viewModel = openAlbum(repo)
        assertThat(viewModel.uiState.value.groupByDay).isTrue()
        assertThat(viewModel.uiState.value.dayGroups).hasSize(2)

        viewModel.onAction(AlbumDetailsAction.ToggleGroupByDay)

        val grid = viewModel.uiState.value
        assertThat(grid.groupByDay).isFalse()
        assertThat(grid.sortOrder).isEqualTo(PhotosOrder.OLDEST_NEWEST)
        assertThat(grid.dayGroups.single().dateLabel).isEmpty()
        assertThat(grid.dayGroups.single().items.map { it.id }).isEqualTo(assets.map { it.id })

        viewModel.onAction(AlbumDetailsAction.ToggleGroupByDay)

        assertThat(viewModel.uiState.value.dayGroups).hasSize(2)
        assertThat(repo.loadedOrders).containsExactly(PhotosOrder.OLDEST_NEWEST)
    }

    @Test
    fun changingTheOrderKeepsTheGroupingAndRandomHasNoDays() = runTest {
        val assets = photosOn("2026-10-23", 1..2) + photosOn("2026-10-24", 1..2)
        val repo = FakeAlbumRepository(sampleAlbum(assetCount = 4), mapOf(1 to AlbumAssetPage(assets, hasMore = false)))
        val viewModel = openAlbum(repo)

        viewModel.onAction(AlbumDetailsAction.SelectSort(PhotosOrder.RANDOM))
        assertThat(viewModel.uiState.value.hasDays).isFalse()
        assertThat(viewModel.uiState.value.groupByDay).isTrue()

        viewModel.onAction(AlbumDetailsAction.SelectSort(PhotosOrder.NEWEST_OLDEST))
        assertThat(viewModel.uiState.value.hasDays).isTrue()
        assertThat(viewModel.uiState.value.dayGroups).hasSize(2)
    }

    @Test
    fun choosingWhatIsAlreadyActiveDoesNotReload() = runTest {
        val repo = FakeAlbumRepository(sampleAlbum(), emptyMap())
        val viewModel = openAlbum(repo)

        viewModel.onAction(AlbumDetailsAction.SelectSort(PhotosOrder.OLDEST_NEWEST))
        viewModel.onAction(AlbumDetailsAction.SelectContentType(ContentType.ALL))

        assertThat(repo.loadedOrders).hasSize(1)
    }

    @Test
    fun shufflePlaysTheWholeAlbumWhileOnlyTheFirstPageIsLoaded() = runTest {
        val album = photosOn("2026-10-24", 1..200)
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 200),
            pages = mapOf(1 to AlbumAssetPage(album.take(50), hasMore = true)),
            randomAssets = album.shuffled().take(150),
            allAssets = album,
        )
        val viewModel = openAlbum(repo)

        val shuffle = viewModel.startShuffle()

        val played = shuffle.firstAssets.toMutableList()
        var hasMore = true
        while (hasMore) {
            val (more, hasMoreAfterThis) = shuffle.loadMore!!()
            played += more
            hasMore = hasMoreAfterThis
        }
        assertThat(played.map { it.id }).containsExactlyElementsIn(album.map { it.id })
        assertThat(viewModel.currentAssets()).hasSize(50)
    }

    @Test
    fun shuffleNeedsNoServerWhenTheWholeAlbumIsLoaded() = runTest {
        val album = photosOn("2026-10-24", 1..3)
        val repo = FakeAlbumRepository(sampleAlbum(), mapOf(1 to AlbumAssetPage(album, hasMore = false)))
        val viewModel = openAlbum(repo)

        val shuffle = viewModel.startShuffle()

        assertThat(shuffle.firstAssets).containsExactlyElementsIn(album)
        assertThat(shuffle.loadMore).isNull()
        assertThat(repo.randomFavorites).isEmpty()
    }

    @Test
    fun shufflePlaysWhatIsLoadedWhenTheServerCannotBeReached() = runTest {
        val firstPage = photosOn("2026-10-24", 1..50)
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 200),
            pages = mapOf(1 to AlbumAssetPage(firstPage, hasMore = true)),
            isOffline = true,
        )

        val shuffle = openAlbum(repo).startShuffle()

        assertThat(shuffle.firstAssets).containsExactlyElementsIn(firstPage)
        assertThat(shuffle.loadMore).isNull()
    }

    @Test
    fun shuffleKeepsToTheFavoritesWhenOnlyThoseAreShown() = runTest {
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 200),
            pages = mapOf(1 to AlbumAssetPage(photosOn("2026-10-24", 1..50), hasMore = true)),
        )
        val viewModel = openAlbum(repo)
        viewModel.onAction(AlbumDetailsAction.ToggleFavoritesOnly)

        viewModel.startShuffle()

        assertThat(repo.randomFavorites.distinct()).containsExactly(true)
    }

    @Test
    fun choosingALayoutKeepsItForTheAlbumWithoutReloading() = runTest {
        val repo = FakeAlbumRepository(sampleAlbum(), emptyMap())
        val viewModel = openAlbum(repo)
        assertThat(viewModel.uiState.value.photoLayout).isEqualTo(PhotoLayout.ORIGINAL)

        viewModel.onAction(AlbumDetailsAction.SelectPhotoLayout(PhotoLayout.SQUARE))

        assertThat(viewModel.uiState.value.photoLayout).isEqualTo(PhotoLayout.SQUARE)
        assertThat(repo.loadedOrders).hasSize(1)
    }

    @Test
    fun reloadingKeepsThePhotosAndTheAlbumTotalUntilTheNewPageArrives() = runTest {
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 60),
            pages = mapOf(1 to AlbumAssetPage(photosOn("2026-10-23", 1..2), hasMore = true)),
        )
        val viewModel = openAlbum(repo)
        val gate = CompletableDeferred<Unit>()
        repo.pageGate = gate
        repo.pages = mapOf(1 to AlbumAssetPage(photosOn("2026-10-24", 1..2), hasMore = true))

        viewModel.onAction(AlbumDetailsAction.SelectSort(PhotosOrder.NEWEST_OLDEST))

        assertThat(viewModel.uiState.value.isLoading).isTrue()
        assertThat(viewModel.currentAssets()).isEqualTo(photosOn("2026-10-23", 1..2))
        assertThat(viewModel.uiState.value.itemCount).isEqualTo(AlbumItemCount.Items(60))
        assertThat(viewModel.uiState.value.dayGroups.map { it.itemCount }).containsExactly(null)

        gate.complete(Unit)

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.currentAssets()).isEqualTo(photosOn("2026-10-24", 1..2))
    }

    @Test
    fun failedReloadShowsTheErrorInsteadOfThePreviousPhotos() = runTest {
        val repo = FakeAlbumRepository(
            album = sampleAlbum(assetCount = 2),
            pages = mapOf(1 to AlbumAssetPage(photosOn("2026-10-23", 1..2), hasMore = false)),
        )
        val viewModel = openAlbum(repo)

        repo.pageError = "offline"
        viewModel.onAction(AlbumDetailsAction.Refresh)

        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("offline")
        assertThat(viewModel.uiState.value.dayGroups).isEmpty()
    }

    private fun TestScope.openAlbum(repo: FakeAlbumRepository): AlbumDetailsViewModel {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val viewModel = AlbumDetailsViewModel(repo, prefs)
        viewModel.initialize("alb-1", "Lyon")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        return viewModel
    }
}
