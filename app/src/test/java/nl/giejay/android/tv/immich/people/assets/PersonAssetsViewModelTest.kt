package nl.giejay.android.tv.immich.people.assets

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.AssetExifInfo
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.people.PeoplePage
import nl.giejay.android.tv.immich.people.PeopleRepository
import nl.giejay.android.tv.immich.people.PersonAssetPage
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PHOTO_LAYOUT
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import org.junit.Rule
import org.junit.Test
import java.util.Date
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PersonAssetsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private val personId = UUID.fromString("00000000-0000-0000-0000-000000000001")

    private class FakePeopleRepository(
        var pages: Map<Int, PersonAssetPage>,
        var failingPages: Set<Int> = emptySet(),
    ) : PeopleRepository {
        val loadedOrders = mutableListOf<PhotosOrder>()
        val loadedTypes = mutableListOf<ContentType>()
        val loadedFavorites = mutableListOf<Boolean>()
        val loadedPages = mutableListOf<Int>()

        /** Pages that wait for [pageGate] before answering, so a test can hold a load in flight. */
        var heldPages: Set<Int> = emptySet()
        val pageGate = CompletableDeferred<Unit>()

        override suspend fun loadPeople(withHidden: Boolean): Either<String, PeoplePage> =
            Either.Right(PeoplePage(emptyList(), 0))

        override suspend fun loadPersonAssets(
            personId: UUID,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, PersonAssetPage> {
            loadedOrders += order
            loadedTypes += contentType
            loadedFavorites += favoritesOnly
            loadedPages += page
            if (page in heldPages) pageGate.await()
            if (page in failingPages) return Either.Left("Server said no")
            return Either.Right(pages[page] ?: PersonAssetPage(emptyList(), false))
        }
    }

    private fun image(id: String, date: Date) =
        Asset(id = id, type = "IMAGE", fileCreatedAt = date)

    @Test
    fun loadsPersonAssetsBuildsDayGroupsMetadataAndAvatarUrl() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val sameDay = Date(1_000_000)
        val repo = FakePeopleRepository(
            mapOf(
                1 to PersonAssetPage(
                    assets = listOf(
                        Asset(
                            id = "a1",
                            type = "IMAGE",
                            exifInfo = AssetExifInfo(
                                city = "Amsterdam",
                                country = "Netherlands",
                                dateTimeOriginal = sameDay,
                            ),
                        ),
                        Asset(id = "a2", type = "VIDEO", fileModifiedAt = sameDay),
                    ),
                    hasMore = false,
                ),
            ),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.personName).isEqualTo("Zoe")
        assertThat(state.avatarUrl).isEqualTo("https://photos.example.com/api/people/$personId/thumbnail")
        assertThat(state.photoCount).isEqualTo(1)
        assertThat(state.videoCount).isEqualTo(1)
        assertThat(state.dayGroups).hasSize(1)
        assertThat(state.locationLabel).isEqualTo("Amsterdam, Netherlands")
        assertThat(state.dateRangeLabel).isNotNull()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1", "a2")
    }

    @Test
    fun cyclesSortContentTypeAndFavoritesInMemory() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            mapOf(1 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = false)),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.sortOrder).isEqualTo(PhotosOrder.NEWEST_OLDEST)

        viewModel.onAction(PersonAssetsAction.CycleSort)
        assertThat(viewModel.uiState.value.sortOrder).isEqualTo(PhotosOrder.OLDEST_NEWEST)

        viewModel.onAction(PersonAssetsAction.CycleSort)
        assertThat(viewModel.uiState.value.sortOrder).isEqualTo(PhotosOrder.RANDOM)
        assertThat(viewModel.uiState.value.dayGroups.map { it.key }).containsExactly("all")

        viewModel.onAction(PersonAssetsAction.CycleContentType)
        assertThat(viewModel.uiState.value.contentType).isEqualTo(ContentType.IMAGE)

        viewModel.onAction(PersonAssetsAction.CycleContentType)
        assertThat(viewModel.uiState.value.contentType).isEqualTo(ContentType.VIDEO)

        viewModel.onAction(PersonAssetsAction.ToggleFavoritesOnly)
        assertThat(viewModel.uiState.value.favoritesOnly).isTrue()
        assertThat(repo.loadedFavorites.last()).isTrue()
    }

    @Test
    fun togglesUseInScreensaverPersistsToScreensaverPeople() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(emptyMap())
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isScreensaverPerson).isFalse()

        viewModel.onAction(PersonAssetsAction.ToggleUseInScreensaver)
        assertThat(viewModel.uiState.value.isScreensaverPerson).isTrue()
        assertThat(prefs.get(SCREENSAVER_PEOPLE)).containsExactly(personId.toString())

        viewModel.onAction(PersonAssetsAction.ToggleUseInScreensaver)
        assertThat(viewModel.uiState.value.isScreensaverPerson).isFalse()
        assertThat(prefs.get(SCREENSAVER_PEOPLE)).isEmpty()
    }

    @Test
    fun loadsMorePagesDeduplicatingAssetsAndSupportsSliderLoadMore() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            mapOf(
                1 to PersonAssetPage(
                    listOf(image("a1", Date(1_000_000)), image("a2", Date(1_000_000))),
                    hasMore = true,
                ),
                2 to PersonAssetPage(
                    listOf(image("a2", Date(1_000_000)), image("a3", Date(2_000_000))),
                    hasMore = true,
                ),
                3 to PersonAssetPage(
                    listOf(image("a3", Date(2_000_000)), image("a4", Date(3_000_000))),
                    hasMore = false,
                ),
            ),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1", "a2")
        assertThat(viewModel.uiState.value.hasMore).isTrue()

        viewModel.onAction(PersonAssetsAction.LoadMore)
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1", "a2", "a3")
        assertThat(viewModel.uiState.value.hasMore).isTrue()

        val (added, hasMoreAfter) = viewModel.loadMoreAssetsForSlider()
        assertThat(added.map { it.id }).containsExactly("a4")
        assertThat(hasMoreAfter).isFalse()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1", "a2", "a3", "a4")
    }

    @Test
    fun stopsPagingWhenTheNextPageAddsNoNewAssets() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            mapOf(
                1 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = true),
                // The server still claims another page, but it only repeats what we already have.
                2 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = true),
            ),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(PersonAssetsAction.LoadMore)

        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1")
        assertThat(viewModel.uiState.value.hasMore).isFalse()
        assertThat(viewModel.uiState.value.isLoadingMore).isFalse()

        // The grid prefetches whenever hasMore is true; it must not request the same page again.
        viewModel.onAction(PersonAssetsAction.LoadMore)
        assertThat(repo.loadedPages).containsExactly(1, 2).inOrder()
    }

    @Test
    fun sortingKeepsTheCurrentGridUntilTheNewPageLands() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            mapOf(1 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = false)),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1")

        // Hold the reload so the intermediate state is observable, as it is on a slow server.
        repo.heldPages = setOf(1)
        repo.pages = mapOf(1 to PersonAssetPage(listOf(image("b1", Date(2_000_000))), hasMore = false))
        viewModel.onAction(PersonAssetsAction.CycleSort)

        assertThat(viewModel.uiState.value.isLoading).isTrue()
        // Unmounting the grid would drop D-pad focus off the chip the user just pressed.
        assertThat(viewModel.uiState.value.dayGroups).isNotEmpty()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1")

        repo.pageGate.complete(Unit)

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("b1")
    }

    @Test
    fun failedReloadShowsTheErrorInsteadOfTheStaleGrid() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            mapOf(1 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = false)),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        repo.failingPages = setOf(1)
        viewModel.onAction(PersonAssetsAction.Refresh)

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Server said no")
        assertThat(viewModel.currentAssets()).isEmpty()
        assertThat(viewModel.uiState.value.dayGroups).isEmpty()
    }

    @Test
    fun malformedPersonIdSurfacesAnErrorInsteadOfThrowing() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(emptyMap())
        val viewModel = PersonAssetsViewModel(repo, prefs)

        viewModel.initialize("not-a-person-id", "Ghost")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        // Blank means "no detail"; the screen shows its own translated error title.
        assertThat(viewModel.uiState.value.errorMessage).isEmpty()
        assertThat(repo.loadedPages).isEmpty()
    }

    @Test
    fun failedPageStopsPrefetchInsteadOfRetryingForever() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            pages = mapOf(1 to PersonAssetPage(listOf(image("a1", Date(1_000_000))), hasMore = true)),
            failingPages = setOf(2),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.onAction(PersonAssetsAction.LoadMore)

        assertThat(viewModel.uiState.value.hasMore).isFalse()
        assertThat(viewModel.uiState.value.isLoadingMore).isFalse()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1")

        // The grid prefetches whenever hasMore is true; a failed page must not be retried.
        viewModel.onAction(PersonAssetsAction.LoadMore)
        assertThat(repo.loadedPages).containsExactly(1, 2).inOrder()
    }

    @Test
    fun sliderLoadMoreWaitsForThePageTheGridIsAlreadyFetching() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            pages = mapOf(
                1 to PersonAssetPage(
                    listOf(image("a1", Date(1_000_000)), image("a2", Date(1_000_000))),
                    hasMore = true,
                ),
                2 to PersonAssetPage(listOf(image("a3", Date(2_000_000))), hasMore = true),
                3 to PersonAssetPage(listOf(image("a4", Date(3_000_000))), hasMore = false),
            ),
        )
        repo.heldPages = setOf(2)
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        // The grid is still fetching page 2 when the slider asks for more assets.
        viewModel.onAction(PersonAssetsAction.LoadMore)
        assertThat(repo.loadedPages).containsExactly(1, 2).inOrder()

        var sliderResult: Pair<List<Asset>, Boolean>? = null
        val sliderCall = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            sliderResult = viewModel.loadMoreAssetsForSlider()
        }
        repo.pageGate.complete(Unit)
        sliderCall.join()

        // Page 3, not a second request for page 2 that would skip a page of assets.
        assertThat(repo.loadedPages).containsExactly(1, 2, 3).inOrder()
        assertThat(sliderResult?.first?.map { it.id }).containsExactly("a4")
        assertThat(sliderResult?.second).isFalse()
        assertThat(viewModel.currentAssets().map { it.id }).containsExactly("a1", "a2", "a3", "a4")
    }

    @Test
    fun theLayoutPrefReshapesTheGridWithoutRefetching() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakePeopleRepository(
            pages = mapOf(1 to PersonAssetPage(listOf(image("a1", Date(0))), hasMore = false)),
        )
        val viewModel = PersonAssetsViewModel(repo, prefs)
        viewModel.initialize(personId.toString(), "Zoe")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        assertThat(viewModel.uiState.value.photoLayout).isEqualTo(PhotoLayout.ORIGINAL)

        prefs.save(PHOTO_LAYOUT, PhotoLayout.SQUARE)

        assertThat(viewModel.uiState.value.photoLayout).isEqualTo(PhotoLayout.SQUARE)
        assertThat(repo.loadedPages).containsExactly(1)
    }
}
